package io.github.djvutopdf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.IOException
import java.nio.file.FileVisitOption
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.Base64
import java.util.EnumSet
import java.util.Properties

/**
 * Warteschlange. Auswahlvorgänge ergänzen sie, sie ersetzen sie nie. Die Dateien und die Ergebnisse fertiger Dateien bleiben über
 * Neustarts hinweg erhalten (queue.properties); so wird nichts doppelt umgewandelt.
 */
object InputRepository {
    private val _items = MutableStateFlow<List<InputItem>>(emptyList())
    val items: StateFlow<List<InputItem>> get() = _items
    private var file: File? = null

    fun init(target: File = File(AppDirs.config, "queue.properties")) {
        file = target
        val p = Properties()
        runCatching { if (target.isFile) target.reader(Charsets.UTF_8).use { p.load(it) } }.onFailure { DebugLog.error("Saved queue not readable", it) }
        val list = ArrayList<InputItem>()
        val done = HashMap<String, ItemResult>()
        for (i in 0 until (p.getProperty("count")?.toIntOrNull() ?: 0)) {
            val path = p.getProperty("$i.path") ?: continue
            val item = InputItem(File(path), p.getProperty("$i.size")?.toLongOrNull() ?: -1)
            list += item
            // Ein Ergebnis gilt nur, solange es die PDF gibt und die DjVu-Datei unverändert ist
            val r = p.getProperty("$i.result")?.let(::decode) ?: continue
            val stamp = FileStamp.of(item.file).let { "${it.size},${it.modified}" }
            if (r.output?.isFile == true && p.getProperty("$i.stamp") == stamp) done[item.id] = r
        }
        _items.value = list
        JobState.setResults(done)
        DebugLog.line("Saved queue: ${list.size} file(s), ${done.size} already converted")
    }

    /** Fügt Einträge hinzu; gibt (neu, bereits vorhanden) zurück. */
    @Synchronized
    fun add(newItems: List<InputItem>): Pair<Int, Int> {
        val cur = _items.value.toMutableList()
        val known = cur.mapTo(HashSet()) { it.id }
        var added = 0
        var dup = 0
        for (it in newItems) if (known.add(it.id)) { cur.add(it); added++ } else dup++
        _items.value = cur
        persist()
        DebugLog.line("Added: $added, already in the queue: $dup, total: ${cur.size}")
        return added to dup
    }

    @Synchronized
    fun remove(id: String) {
        _items.value = _items.value.filterNot { it.id == id }
        persist()
    }

    @Synchronized
    fun clear() {
        _items.value = emptyList()
        persist()
    }

    // ------------------------------------------------------------------ Speichern

    @Synchronized
    fun persist() {
        val f = file ?: return
        val p = Properties()
        val results = JobState.results.value
        p.setProperty("count", _items.value.size.toString())
        _items.value.forEachIndexed { i, it ->
            p.setProperty("$i.path", it.file.path)
            p.setProperty("$i.size", it.size.toString())
            results[it.id]?.takeIf { r -> r.status == ItemStatus.DONE }?.let { r ->
                p.setProperty("$i.result", encode(r))
                p.setProperty("$i.stamp", FileStamp.of(it.file).let { s -> "${s.size},${s.modified}" })
            }
        }
        runCatching { writeAtomically(f) { p.store(it, null) } }.onFailure { DebugLog.error("Queue could not be saved", it) }
    }

    private fun pack(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())
    private fun unpack(s: String) = String(Base64.getDecoder().decode(s))

    /** Fertiges Ergebnis: „Ausgabe;Seiten;Bytes;beschädigte Seiten;fehlende Dateien“ (Texte in Base64). */
    internal fun encode(r: ItemResult) =
        listOf(pack(r.output?.path.orEmpty()), r.pages, r.bytes, r.damaged.joinToString(","), r.missing.joinToString(",", transform = ::pack)).joinToString(";")

    internal fun decode(s: String): ItemResult? = runCatching {
        val (out, pages, bytes, damaged, missing) = s.split(';')
        ItemResult(
            ItemStatus.DONE, output = File(unpack(out)), pages = pages.toInt(), bytes = bytes.toLong(),
            damaged = damaged.split(',').mapNotNull { it.toIntOrNull() }, missing = missing.split(',').filter { it.isNotEmpty() }.map(::unpack)
        )
    }.getOrNull()
}

/** Dateien auf dem Datenträger finden. */
object FileFinder {
    /** Alle DjVu-Dateien eines Ordners (optional mit Unterordnern), Ordner für Ordner nach Namen sortiert. */
    fun list(dir: File, recursive: Boolean, cancelled: () -> Boolean = { false }): List<InputItem> {
        val out = ArrayList<InputItem>()
        Files.walkFileTree(dir.toPath(), EnumSet.of(FileVisitOption.FOLLOW_LINKS), if (recursive) Int.MAX_VALUE else 1, object : SimpleFileVisitor<Path>() {
            override fun visitFile(f: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (attrs.isRegularFile && Djvu.isDjvu(f.fileName.toString())) out.add(InputItem.of(f.toFile()))
                return if (cancelled()) FileVisitResult.TERMINATE else FileVisitResult.CONTINUE
            }
            override fun visitFileFailed(f: Path, e: IOException): FileVisitResult {
                if (f == dir.toPath()) throw e
                DebugLog.line("Not readable: $f (${e.javaClass.simpleName})")
                return FileVisitResult.CONTINUE
            }
            override fun postVisitDirectory(d: Path, e: IOException?) = FileVisitResult.CONTINUE
        })
        DebugLog.line("Folder ${dir.path}: ${out.size} DjVu file(s), subfolders: $recursive")
        return withoutComponents(out).sortedWith(compareBy({ it.folder.lowercase() }, { it.name.lowercase() }))
    }

    /**
     * Ein indirektes Dokument besteht aus einer Indexdatei und je einer Datei pro Seite. Die Seitendateien sind keine eigenen
     * Bücher und kommen deshalb nicht einzeln in die Warteschlange.
     */
    private fun withoutComponents(files: List<InputItem>): List<InputItem> = files.groupBy { it.folder }.flatMap { (_, list) ->
        val index = if (list.size < 2) emptyList() else list.filter { Djvu.header(it.file)?.indirect == true }
        val parts = index.flatMapTo(HashSet()) { i -> Decoder.components(i.file).filter { it != i.name } }
        if (parts.isEmpty()) return@flatMap list
        val (own, pages) = list.partition { it.name !in parts }
        if (pages.isNotEmpty()) DebugLog.line("${pages.size} file(s) belong to ${index.map { it.name }} and are not added separately")
        own
    }

    data class MarkdownResult(val found: List<InputItem>, val missing: List<String>)

    fun resolveMarkdown(text: String, base: File?): MarkdownResult {
        val found = ArrayList<InputItem>()
        val missing = ArrayList<String>()
        val entries = MarkdownList.parse(text)
        for (e in entries) {
            val f = resolve(e.path, base) ?: resolve(e.raw, base)
            if (f != null) found.add(InputItem.of(f)) else missing += e.raw
        }
        DebugLog.line("Markdown: ${entries.size} entries, found ${found.size}, missing ${missing.size}")
        return MarkdownResult(found, missing)
    }

    private fun resolve(path: String, base: File?): File? {
        val home = System.getProperty("user.home").orEmpty()
        val p = if (path.startsWith("~/") || path.startsWith("~\\")) File(home, path.drop(2)) else File(path)
        val full = if (p.isAbsolute) p else File(base ?: return null, path)
        if (full.isFile) return full
        // Listen von anderen Rechnern: Rückwärtsschrägstriche und abweichende Groß- und Kleinschreibung
        val segments = path.split('/', '\\').filter { it.isNotEmpty() && it != "." }
        var cur = if (p.isAbsolute) return null else base!!
        for (seg in segments) cur = when {
            seg == ".." -> cur.absoluteFile.parentFile ?: return null
            else -> File(cur, seg).takeIf { it.exists() } ?: cur.listFiles()?.firstOrNull { it.name.equals(seg, ignoreCase = true) } ?: return null
        }
        return cur.takeIf { it.isFile }
    }
}
