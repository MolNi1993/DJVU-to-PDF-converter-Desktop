package io.github.djvutopdf

import java.net.URLDecoder

/**
 * Liest eine Markdown-Liste mit DjVu-Pfaden.
 *
 * Unterstützt:
 *  - Aufzählungen "- datei.djvu", "* datei.djvu", "+ datei.djvu", "1. datei.djvu"
 *  - Links "[Titel](Ordner/Datei%20Name.djvu)", "[Titel](<Ordner/Datei Name.djvu>)" und "<Ordner/Datei.djvu>" – maßgeblich ist
 *    das Linkziel; Klammern im Dateinamen sind erlaubt
 *  - Aufgabenlisten "- [x] datei.djvu" (wird übernommen) und "- [ ] datei.djvu" (wird übersprungen)
 *  - Code-Formatierung `datei.djvu`, Kommentare (<!-- … -->), Überschriften und Leerzeilen werden ignoriert
 *  - Absolute Pfade (/home/…, C:\…, file://…) und relative Pfade (bezogen auf einen Basisordner)
 */
object MarkdownList {

    /** [path] = Pfad mit aufgelösten Prozentzeichen; [raw] = wie er in der Liste steht (für Namen wie „100%25.djvu“). */
    data class Entry(val path: String, val raw: String, val line: Int)

    private val linkRegex = Regex("""\[[^\]]*]\(\s*(<[^>]+>|(?:[^()]|\([^()]*\))+)\)""")
    private val angleRegex = Regex("""<([^>]+\.djvu?)>""", RegexOption.IGNORE_CASE)
    private val listPrefix = Regex("""^\s*(?:[-*+]|\d+[.)])\s+""")
    private val taskPrefix = Regex("""^\[([ xX])]\s*""")
    private val drive = Regex("""^/[A-Za-z]:""")

    fun parse(text: String): List<Entry> {
        val out = ArrayList<Entry>()
        var inComment = false
        var inFence = false
        text.removePrefix("\uFEFF").lines().forEachIndexed { idx, raw ->
            var line = raw.trim()
            if (line.startsWith("```")) { inFence = !inFence; return@forEachIndexed }
            if (inComment) {
                if (line.contains("-->")) { inComment = false; line = line.substringAfter("-->").trim() } else return@forEachIndexed
            }
            if (line.contains("<!--")) {
                val before = line.substringBefore("<!--")
                inComment = !line.substringAfter("<!--").contains("-->")
                line = before.trim()
            }
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(">")) return@forEachIndexed
            line = line.replace(listPrefix, "")
            val task = taskPrefix.find(line)
            if (task != null) {
                if (task.groupValues[1] == " ") return@forEachIndexed
                line = line.substring(task.range.last + 1).trim()
            }
            val link = linkRegex.find(line)
            var path = when {
                link != null -> link.groupValues[1].trim().substringBefore(" \"").trim().removeSurrounding("<", ">")
                angleRegex.find(line) != null -> angleRegex.find(line)!!.groupValues[1]
                else -> line
            }
            path = unwrap(path.trim())
            if (path.startsWith("file://")) path = path.removePrefix("file://").let { if (drive.containsMatchIn(it)) it.drop(1) else it }
            if (!Djvu.isDjvu(path)) return@forEachIndexed
            val decoded = if ('%' in path) try { URLDecoder.decode(path.replace("+", "%2B"), "UTF-8") } catch (_: Exception) { path } else path
            out += Entry(decoded, path, idx + 1)
        }
        return out.distinctBy { it.path }
    }

    /** Entfernt Anführungszeichen und Hervorhebungen, die den ganzen Pfad umschließen – nicht aber „_scan.djvu“. */
    private fun unwrap(s: String): String {
        var p = s
        while (p.length > 2 && p.first() == p.last() && p.first() in "`\"'*_") p = p.substring(1, p.length - 1).trim()
        return p
    }
}
