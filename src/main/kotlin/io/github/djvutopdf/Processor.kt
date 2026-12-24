package io.github.djvutopdf

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max

/** Wandelt einen Stapel um. Auf Rechnern mit mehreren Kernen laufen mehrere Dateien gleichzeitig, jede in einem eigenen Prozess. */
class Processor(private val items: List<InputItem>, private val settings: AppSettings, private val onProgress: (Progress) -> Unit) {
    private val startMono = System.nanoTime()
    private var lastEmit = 0L
    private val eta = EtaEstimator()
    private var progress = Progress(running = true, phase = Phase.RUNNING, startedAt = System.currentTimeMillis(), fileCount = items.size)

    /** Umfang je Datei, geschätzt aus der Zahl ihrer Bestandteile (Seiten). */
    private val weights = items.map { (Djvu.header(it.file)?.parts ?: 1).toDouble() }
    private val total = weights.sum().coerceAtLeast(1.0)
    private var doneWeight = 0.0
    private val active = LinkedHashMap<Int, FileProgress>()

    private fun now() = (System.nanoTime() - startMono) / 1_000_000
    private fun cancelled() = JobState.cancelRequested

    fun run() {
        val threads = settings.parallel(items.size)
        DebugLog.section("Job")
        DebugLog.line("Start: ${items.size} file(s), $threads at a time, output folder ${settings.outDir ?: "next to each file"}")
        DebugLog.line("Conversion program: ${Decoder.program} (${Decoder.program.length()} bytes)")
        emit(force = true)
        val next = AtomicInteger(0)
        val workers = (1 until threads).map { n -> Thread({ work(next) }, "convert-$n").apply { isDaemon = true; start() } }
        work(next)
        workers.forEach { it.join() }

        synchronized(this) {
            // Ein Stopp nach der letzten Datei ändert nichts mehr
            val wasCancelled = cancelled() && progress.okCount + progress.failCount < items.size
            progress = progress.copy(running = false, phase = if (wasCancelled) Phase.CANCELLED else Phase.DONE)
            JobState.removeWhere { it.status == ItemStatus.PENDING }
            emit(force = true)
            DebugLog.line("End: ${progress.okCount} done, ${progress.failCount} failed, cancelled: $wasCancelled, ${now()} ms")
        }
    }

    private fun work(next: AtomicInteger) {
        while (!cancelled()) {
            val i = next.getAndIncrement()
            if (i >= items.size) return
            val item = items[i]
            step(i, FileProgress(), force = true)
            JobState.setResult(item.id, ItemResult(ItemStatus.CONVERTING))
            var ok = false
            var failed = false
            try {
                val r = convert(i, item)
                JobJournal.done(item.id, r)
                JobState.setResult(item.id, r)
                ok = true
            } catch (e: CancelledException) {
                JobState.setResult(item.id, ItemResult(ItemStatus.CANCELLED))
                DebugLog.line("${item.name}: cancelled")
            } catch (e: Throwable) {
                DebugLog.error("${item.name}: failed", e)
                JobState.setResult(item.id, ItemResult(ItemStatus.FAILED, message = e.userText()))
                failed = true
            }
            synchronized(this) {
                active.remove(i)
                doneWeight += weights[i]
                progress = progress.copy(okCount = progress.okCount + if (ok) 1 else 0, failCount = progress.failCount + if (failed) 1 else 0)
                emit(force = true)
            }
        }
    }

    private fun convert(index: Int, item: InputItem): ItemResult {
        val t0 = now()
        val src = item.file
        if (!src.isFile || !Files.isReadable(src.toPath())) throw UserException(Txt.get("err_input_unreadable"))
        val size = src.length()
        DebugLog.line("File: ${src.path} ($size bytes)")
        if (size > Int.MAX_VALUE) throw UserException(Txt.get("err_size"))
        if (size == 0L || Djvu.header(src) == null) DebugLog.line("  no DjVu header")
        val dir = Output.folderFor(item, settings)
        if (!dir.isDirectory) throw UserException(Txt.get("err_output_unavailable"))

        val parts = ArrayList<String>()
        val sink = object : Decoder.Sink {
            override fun progress(page: Int, pages: Int, within: Double) =
                step(index, FileProgress(page, pages, ((page - 1 + within) / max(1, pages)).toFloat().coerceIn(0f, 1f)))
            override fun component(name: String) { parts += name }
            override fun log(line: String) = DebugLog.line("  [${item.name}] $line")
        }
        var tmp: Path? = null
        val copy = shortCopy(src)
        try {
            val temp = Output.createTemp(dir).also { tmp = it }
            JobJournal.writing(temp.toFile())
            val s = Decoder.convert(copy?.second ?: src, temp.toFile(), Output.stem(item.name), Decoder.placeholder(), sink, ::cancelled)
            val missing = parts.filter { it != src.name && !File(src.parentFile, it).isFile }
            if (missing.isNotEmpty()) DebugLog.line("  Indirect document, ${missing.size} of ${parts.size} part(s) missing: ${missing.take(20)}")
            if (s.damaged.size >= s.pages) throw UserException(
                Txt.get("err_all_damaged", s.pages) + if (missing.isEmpty()) "" else "\n" + missingText(missing)
            )
            if (Files.size(temp) != s.bytes) throw UserException(Txt.get("err_space"))
            val out = Output.moveToFreeName(temp, dir, Output.baseName(item.name, dir))
            tmp = null
            DebugLog.line("Saved: ${out.path}, $s, ${now() - t0} ms")
            return ItemResult(ItemStatus.DONE, output = out, pages = s.pages, bytes = s.bytes, damaged = s.damaged, missing = missing)
        } finally {
            tmp?.let { runCatching { Files.deleteIfExists(it) }.onFailure { e -> DebugLog.error("Incomplete output not deleted", e) } }
            copy?.first?.deleteRecursively()
        }
    }

    /**
     * Windows: DjVuLibre öffnet weder sehr lange Pfade noch zuverlässig Netzwerkpfade. Solche Dateien werden vorher in den eigenen
     * Zwischenordner kopiert, indirekte Dokumente samt den Dateien neben ihnen. Rückgabe: Ordner zum Aufräumen und Datei.
     */
    private fun shortCopy(src: File): Pair<File, File>? {
        if (!AppDirs.isWindows || src.path.length < 240 && !src.path.startsWith("\\\\")) return null
        val dir = Files.createTempDirectory(AppDirs.temp.toPath(), "job-").toFile()
        try {
            val target = File(dir, if (src.name.length < 100) src.name else "document.djvu")
            DebugLog.line("  Working on a copy: $target")
            src.copyTo(target)
            if (Djvu.header(src)?.indirect == true) src.parentFile.listFiles { f -> f.isFile && f.name != src.name && f.name.length < 100 }?.forEach {
                if (cancelled()) throw CancelledException()
                it.copyTo(File(dir, it.name), overwrite = true)
            }
            return dir to target
        } catch (e: Throwable) { dir.deleteRecursively(); throw e }
    }

    private fun step(index: Int, p: FileProgress, force: Boolean = false) = synchronized(this) {
        active[index] = p
        emit(force)
    }

    private fun emit(force: Boolean = false) {
        val elapsed = now()
        if (!force && elapsed - lastEmit < 120) return
        lastEmit = elapsed
        val f = if (progress.phase == Phase.DONE) 1f
        else ((doneWeight + active.entries.sumOf { (i, p) -> weights[i] * p.fraction }) / total).toFloat().coerceIn(0f, if (progress.running) 0.999f else 1f)
        val remaining = when (progress.phase) { Phase.CANCELLED -> null; Phase.DONE -> 0L; else -> eta.update(elapsed, f.toDouble()) }
        progress = progress.copy(
            fraction = f, elapsedMs = elapsed, remainingMs = remaining, emittedAt = System.currentTimeMillis(),
            active = active.entries.associate { (i, p) -> items[i].id to p }
        )
        JobState.progress.value = progress
        onProgress(progress)
    }

    companion object {
        /** „Im Ordner der Datei fehlen 3 Bestandteile: a.djvu, b.djvu …“ */
        fun missingText(names: List<String>) =
            Txt.get("missing_parts", names.size, names.take(5).joinToString(", ") { Txt.iso(it) } + if (names.size > 5) " …" else "")

        /** 3, 7, 8, 9 → „3, 7–9“ */
        fun ranges(pages: List<Int>): String {
            val out = ArrayList<String>()
            var i = 0
            while (i < pages.size) {
                var j = i
                while (j + 1 < pages.size && pages[j + 1] == pages[j] + 1) j++
                out += if (j > i) "${pages[i]}–${pages[j]}" else "${pages[i]}"
                i = j + 1
            }
            return out.joinToString(", ")
        }
    }
}

/** Startet einen Auftrag in einem eigenen Thread. Solange er läuft, geht der Rechner nicht in den Ruhezustand. */
object JobRunner {
    @Volatile var running = false
        private set
    /** Wird bei jedem Fortschritt (Taskleiste) und am Ende aufgerufen. */
    @Volatile var onTick: (Progress) -> Unit = {}

    @Synchronized
    fun start(items: List<InputItem>, settings: AppSettings) {
        if (running) return
        running = true
        JobState.cancelRequested = false
        JobState.setResults(items.associate { it.id to ItemResult(ItemStatus.PENDING) })
        JobState.progress.value = Progress(running = true, phase = Phase.RUNNING, startedAt = System.currentTimeMillis(), fileCount = items.size)
        JobJournal.begin(items.map { it.id })
        Thread({ KeepAwake.during { run(items, settings) } }, "job").start()
    }

    private fun run(items: List<InputItem>, settings: AppSettings) {
        try {
            Processor(items, settings) { p -> runCatching { onTick(p) } }.run()
        } catch (t: Throwable) {
            DebugLog.error("Unexpected error in the job", t)
            JobState.removeWhere { it.status != ItemStatus.DONE && it.status != ItemStatus.FAILED }
            JobState.progress.value = JobState.progress.value.copy(running = false, phase = Phase.DONE, active = emptyMap())
            runCatching { onTick(JobState.progress.value) }
        } finally {
            InputRepository.persist() // erst die Ergebnisse sichern, dann das Journal löschen
            JobJournal.clear()
            running = false
        }
    }

    fun cancel() {
        DebugLog.line("Stop requested")
        JobState.cancelRequested = true
        Decoder.stopAll()
    }
}
