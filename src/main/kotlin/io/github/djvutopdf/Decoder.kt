package io.github.djvutopdf

import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class CancelledException : RuntimeException()

/**
 * Ruft das Umwandlungsprogramm „djvu2pdf“ auf (Ordner native/, derselbe Kern wie in der Android-App). Jede Datei bekommt einen
 * eigenen Prozess: Eine beschädigte Datei, an der DjVuLibre scheitert, reißt so nie das ganze Programm mit.
 */
object Decoder {
    /** Ergebnis einer Umwandlung; [damaged] zählt Seiten ab 1. */
    data class Summary(val pages: Int, val textPages: Int, val words: Int, val outline: Int, val bytes: Long, val damaged: List<Int>)

    interface Sink {
        /** [page] zählt ab 1, [within] ist der Fortschritt innerhalb der Seite (0…1). */
        fun progress(page: Int, pages: Int, within: Double) {}
        /** Datei, die ein indirektes Dokument neben seiner Indexdatei braucht. */
        fun component(name: String) {}
        fun log(line: String) {}
    }

    private val running = ConcurrentHashMap.newKeySet<Process>()

    val program: File by lazy {
        val name = if (AppDirs.isWindows) "djvu2pdf.exe" else "djvu2pdf"
        System.getProperty("djvutopdf.core")?.let(::File) ?: File(File(AppDirs.programDir ?: File("."), "app"), name)
    }

    /** Beendet alle laufenden Umwandlungen sofort. */
    fun stopAll() = running.forEach { it.destroyForcibly() }

    /** Dateien, aus denen ein indirektes Dokument besteht; bei anderen Dokumenten und bei Fehlern leer. */
    fun components(input: File): List<String> = runCatching {
        val p = ProcessBuilder(program.path, "--components", input.path).redirectError(ProcessBuilder.Redirect.DISCARD)
            .apply { DesktopIntegration.cleanEnvironment(environment()) }.start()
        p.outputStream.close()
        val names = p.inputStream.bufferedReader(Charsets.UTF_8).readLines().filter { it.isNotEmpty() }
        if (p.waitFor() == 0) names else emptyList()
    }.onFailure { DebugLog.error("Parts of ${input.name} not readable", it) }.getOrDefault(emptyList())

    fun convert(input: File, output: File, title: String, placeholder: String, sink: Sink, cancelled: () -> Boolean = { false }): Summary {
        val p = try {
            ProcessBuilder(program.path, "--worker").redirectError(ProcessBuilder.Redirect.DISCARD).apply { DesktopIntegration.cleanEnvironment(environment()) }.start()
        } catch (e: IOException) {
            DebugLog.error("Conversion program does not start: $program", e)
            throw UserException(Txt.get("err_core_missing"), e)
        }
        running += p
        try {
            if (cancelled()) throw CancelledException()
            // Der Datenstrom bleibt offen: Endet dieses Programm, beendet sich auch die Umwandlung
            val out = p.outputStream
            try {
                listOf(input.path, output.path, title, AppInfo.TITLE, placeholder).forEach { out.write(it.replace("\u0000", "").toByteArray()); out.write(0) }
                out.flush()
            } catch (e: IOException) { DebugLog.line("  Conversion program ended early (${e.brief()})") } // die Ursache steht im Rückgabewert

            var result: Summary? = null
            var error: String? = null
            p.inputStream.bufferedReader(Charsets.UTF_8).forEachEvent { kind, text ->
                when (kind) {
                    'P' -> { val (a, b, c) = text.split('\t'); sink.progress(a.toInt(), b.toInt(), c.toInt() / 1000.0) }
                    'C' -> sink.component(text)
                    'L' -> sink.log(text)
                    'R' -> result = parse(text)
                    'E' -> error = text
                }
            }
            val code = p.waitFor()
            if (cancelled()) throw CancelledException()
            error?.let { throw translate(it) }
            result?.let { return it }
            DebugLog.line("  Conversion program ended with code $code (0x${Integer.toHexString(code)}) and without a result")
            throw UserException(Txt.get("err_crash", Txt.num(code.toString())))
        } finally {
            running -= p
            runCatching { p.outputStream.close() }
            if (p.isAlive) p.destroyForcibly()
            p.waitFor(5, TimeUnit.SECONDS) // erst dann ist die Ausgabedatei unter Windows frei
        }
    }

    private fun BufferedReader.forEachEvent(block: (Char, String) -> Unit) = try {
        while (true) {
            val line = readLine() ?: break
            if (line.length >= 2 && line[1] == '\t') block(line[0], line.substring(2))
        }
    } catch (e: IOException) { DebugLog.line("  Connection to the conversion program lost (${e.brief()})") }

    internal fun parse(s: String): Summary {
        val m = s.split(';').associate { it.substringBefore('=') to it.substringAfter('=', "") }
        fun n(key: String) = m[key]?.toIntOrNull() ?: 0
        return Summary(n("pages"), n("text"), n("words"), n("outline"), m["bytes"]?.toLongOrNull() ?: 0, m["damaged"].orEmpty().split(',').mapNotNull { it.toIntOrNull() })
    }

    /** Meldungen des Kerns sind englisch; die häufigen Fälle bekommen einen Text in der Oberflächensprache. */
    private fun translate(e: String): UserException {
        val detail = e.substringAfter(": ", "").trim().takeUnless { it == "EOF" }.orEmpty() // sagt niemandem etwas
        return UserException(when {
            "PDF write failed" in e -> Txt.get("err_space")
            "PDF output cannot be created" in e -> Txt.get("err_no_access")
            "out of memory" in e -> Txt.get("err_memory")
            "DjVu" in e -> Txt.get("err_format") + if (detail.isEmpty()) "" else " (${Txt.iso(detail)})"
            else -> Txt.get("err_generic", Txt.iso(e))
        }, IOException(e))
    }

    /**
     * Hinweis auf Seiten, die sich nicht lesen lassen. Die PDF benutzt dafür eine Schrift mit lateinischen Buchstaben; in anderen
     * Schriften steht dort der englische Text.
     */
    fun placeholder(): String = Txt.raw("placeholder_page").takeIf { t -> t.all { it.code <= 0xFF || it in "–—‘’“”…€" } }
        ?: "Page %d could not be read (damaged DjVu data)."
}
