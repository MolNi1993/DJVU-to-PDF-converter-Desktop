package io.github.djvutopdf

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.apache.pdfbox.pdmodel.PDDocument
import java.io.File
import java.util.concurrent.Executors
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ganze Aufträge: Stapel, Fehler, Stopp, Wiederaufnahme. */
class JobTest {
    @BeforeTest fun init() = TestSupport.init()

    private val dir = TestSupport.dir()
    private fun item(sample: String, name: String) = InputItem.of(TestSupport.sample(sample, File(dir, name)))
    private fun result(i: InputItem) = JobState.results.value[i.id]!!
    private fun run(items: List<InputItem>, s: AppSettings = AppSettings()) {
        InputRepository.add(items)
        JobRunner.start(items, s)
        TestSupport.waitFor(60_000) { !JobRunner.running }
    }
    private fun pages(f: File) = PDDocument.load(f).use { it.numberOfPages }
    private fun leftovers() = dir.walk().filter { Output.isTemp(it) }.toList()

    @Test fun batchWithGoodAndBadFiles() {
        val good = item("book.djvu", "Buch ä.djvu")
        val bad = InputItem.of(File(dir, "kaputt.djvu").apply { writeText("kein DjVu") })
        val gone = InputItem.of(File(dir, "weg.djvu"))
        val more = item("album.djvu", "Album.djv")
        File(dir, "Album.pdf").writeText("bleibt")
        val seen = ArrayList<Progress>()
        JobRunner.onTick = { synchronized(seen) { seen += it } }
        run(listOf(good, bad, gone, more), AppSettings(parallel = 1))
        JobRunner.onTick = {}
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.FAILED, ItemStatus.FAILED, ItemStatus.DONE), listOf(good, bad, gone, more).map { result(it).status })
        assertEquals("Buch ä.pdf" to 3, result(good).output!!.name to pages(result(good).output!!))
        assertEquals("Album (2).pdf", result(more).output!!.name)
        assertEquals("bleibt", File(dir, "Album.pdf").readText())
        assertEquals(Txt.get("err_format"), result(bad).message!!.substringBefore(" ("))
        assertEquals(Txt.get("err_input_unreadable"), result(gone).message)
        assertTrue(leftovers().isEmpty())
        val p = JobState.progress.value
        assertEquals(listOf<Any>(Phase.DONE, 1f, 2, 2, 0), listOf(p.phase, p.fraction, p.okCount, p.failCount, p.active.size))
        assertTrue(seen.zipWithNext().all { (a, b) -> b.fraction >= a.fraction - 1e-4f }, "Fortschritt läuft nie rückwärts")
        assertNull(JobJournal.interrupted.value)
    }

    @Test fun severalFilesAtOnceIntoOneFolder() {
        val out = File(dir, "Aus ä").apply { mkdirs() }
        val items = (1..12).map { item("book.djvu", "Ordner $it/Gleicher Name.djvu") }
        run(items, AppSettings(outDir = out, parallel = 4))
        assertTrue(items.all { result(it).status == ItemStatus.DONE })
        assertEquals(12, items.map { result(it).output!!.path }.toSet().size)
        assertEquals(12, out.listFiles()!!.size)
        assertTrue(File(out, "Gleicher Name.pdf").isFile && File(out, "Gleicher Name (12).pdf").isFile)
        assertTrue(out.listFiles()!!.all { pages(it) == 3 })
    }

    @Test fun damagedAndMissingPagesAreReported() {
        listOf("index.djvu", "color.djvu").forEach { TestSupport.sample("indirect/$it", File(dir, "i/$it")) }
        val half = InputItem.of(File(dir, "i/index.djvu"))
        TestSupport.sample("indirect/index.djvu", File(dir, "n/index.djvu"))
        val none = InputItem.of(File(dir, "n/index.djvu"))
        run(listOf(half, none))
        assertEquals(ItemStatus.DONE, result(half).status)
        assertEquals(listOf("ink.djvu") to 1, result(half).missing to result(half).damaged.size)
        assertEquals(ItemStatus.FAILED, result(none).status, "Eine PDF nur aus Hinweisseiten nützt niemandem")
        assertTrue("color.djvu" in result(none).message!!)
        assertEquals(listOf("index.djvu"), File(dir, "n").list()!!.toList())
    }

    @Test fun stoppingLeavesNothingBehind() {
        val items = (1..60).map { item("album.djvu", "S$it.djvu") }
        InputRepository.add(items)
        JobRunner.start(items, AppSettings(parallel = 2))
        TestSupport.waitFor { JobState.progress.value.okCount >= 3 }
        JobRunner.cancel()
        val t = System.currentTimeMillis()
        TestSupport.waitFor { !JobRunner.running }
        assertTrue(System.currentTimeMillis() - t < 4000)
        assertEquals(Phase.CANCELLED, JobState.progress.value.phase)
        assertTrue(leftovers().isEmpty())
        val done = items.filter { JobState.results.value[it.id]?.status == ItemStatus.DONE }
        assertTrue(done.size in 3..59)
        done.forEach { assertEquals(2, pages(result(it).output!!)) }
        assertEquals(done.size, dir.listFiles { f -> f.name.endsWith(".pdf") }!!.size)
    }

    @Test fun interruptedJobContinues() {
        val store = File(dir, "job.log")
        val a = item("ink.djvu", "a.djvu"); val b = item("ink.djvu", "b.djvu")
        InputRepository.add(listOf(a, b))
        JobJournal.init(store)
        JobJournal.begin(listOf(a.id, b.id))
        val pdf = File(dir, "a.pdf").apply { writeText("x") }
        val r = ItemResult(ItemStatus.DONE, output = pdf, pages = 4, bytes = 9, damaged = listOf(3), missing = listOf("ü.djvu"))
        JobJournal.done(a.id, r)
        val half = Output.createTemp(dir).toFile().apply { writeText("halb") }
        val foreign = File(dir, "fremd.pdf").apply { writeText("x") }
        JobJournal.writing(half); JobJournal.writing(foreign)
        store.appendText("D abgeschn") // Stromausfall beim Schreiben
        JobState.clearResults()
        JobJournal.init(store)
        JobJournal.recover()
        assertEquals(1 to 1, assertNotNull(JobJournal.interrupted.value).let { it.done to it.open })
        assertEquals(mapOf(a.id to r), JobState.results.value)
        assertTrue(!half.exists() && foreign.exists(), "nur eigene Zwischendateien löschen")
    }

    /** Die Steuerung des Fensters: hinzufügen, umwandeln, überspringen, wiederholen, zurücksetzen. */
    @Test fun controllerFlow() {
        val ui = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val c = Converter(CoroutineScope(ui))
        fun <T> on(block: () -> T): T = runBlocking { withContext(ui) { block() } }
        fun idle() = TestSupport.waitFor(60_000) { !on { c.busy } && !JobRunner.running }
        val book = TestSupport.sample("book.djvu", File(dir, "q/Buch.djvu"))
        TestSupport.sample("ink.djvu", File(dir, "q/tief/Tinte.djvu"))
        on { c.add(listOf(File(dir, "q"))) }; idle()
        assertEquals(listOf("Buch.djvu"), InputRepository.items.value.map { it.name })
        SettingsStore.update { it.copy(includeSubfolders = true) }
        on { c.add(listOf(File(dir, "q"), File(dir, "Text.txt").apply { writeText("- x") })) }; idle()
        assertEquals(2, InputRepository.items.value.size)
        assertEquals("Text.txt", on { c.droppedList }?.name)
        on { c.start() }; TestSupport.waitFor { JobState.results.value.isNotEmpty() }; idle()
        assertTrue(File(dir, "q/Buch.pdf").isFile && File(dir, "q/tief/Tinte.pdf").isFile)
        on { c.start() }
        assertTrue(on { c.askAgain }, "alles fertig: nachfragen")
        on { c.askAgain = false; c.start(again = true) }; TestSupport.waitFor { File(dir, "q/Buch (2).pdf").exists() }; idle()
        // Ausgabeordner gibt es nicht
        on { c.chooseOutDir(File(dir, "gibt es nicht")); c.start(again = true) }; idle()
        assertTrue(assertNotNull(on { c.access }).chosenFolder)
        val out = File(dir, "aus").apply { mkdirs() }
        on { c.chooseOutDir(out) }; TestSupport.waitFor { out.list()!!.count { it.endsWith(".pdf") } == 2 }; idle()
        on { c.reset() }
        assertTrue(InputRepository.items.value.isEmpty() && SettingsStore.current.outDir == null)
        assertTrue(book.isFile && File(out, "Buch.pdf").isFile, "Dateien bleiben unberührt")
        ui.close()
    }
}
