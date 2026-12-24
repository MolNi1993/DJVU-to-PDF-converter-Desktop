package io.github.djvutopdf

import java.io.File
import java.nio.file.Files

/** Hilfen für die Tests. */
object TestSupport {
    fun init(lang: String = "de") {
        val d = dir()
        Prefs.init(File(d, "settings.properties"))
        SettingsStore.init()
        AppLanguage.set(lang)
        DebugLog.init(File(d, "logs"))
        InputRepository.init(File(d, "queue.properties"))
        JobJournal.init(File(d, "job.log"))
        JobState.clearResults()
        JobState.progress.value = Progress()
        JobState.cancelRequested = false
    }

    /** Neuer Ordner mit Leerzeichen, Umlaut und chinesischen Zeichen im Namen. */
    fun dir(): File = Files.createTempDirectory("djvu tästs 书 ").toFile()

    /** Beispieldokument aus src/test/resources/samples nach [target] kopieren. */
    fun sample(name: String, target: File): File {
        target.parentFile.mkdirs()
        TestSupport::class.java.getResourceAsStream("/samples/$name")!!.use { i -> target.outputStream().use { i.copyTo(it) } }
        return target
    }

    fun waitFor(timeoutMs: Long = 30_000, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!ok()) { check(System.currentTimeMillis() < end) { "timeout" }; Thread.sleep(15) }
    }
}
