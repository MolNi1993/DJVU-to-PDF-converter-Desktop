package io.github.djvutopdf

import io.github.djvutopdf.ui.formatDuration
import java.io.File
import java.util.Properties
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LogicTest {
    @BeforeTest fun init() = TestSupport.init()

    @Test fun markdownList() {
        fun paths(md: String) = MarkdownList.parse(md.trimIndent()).map { it.path }
        assertEquals(
            listOf("Bericht.djvu", "Scans/Atlas 2024.djvu", "Anhang.djv", "Code Name.djvu", "/data/Abs.DJVU", "Ordner/Spitz.djvu"),
            paths("""
                # Bücher
                - Bericht.djvu
                * [Atlas](Scans/Atlas%202024.djvu)
                1. [x] Anhang.djv
                - [ ] Bereits erledigt.djvu
                <!-- - Kommentar.djvu -->
                - Notiz.txt
                - `Code Name.djvu`
                - /data/Abs.DJVU
                - <Ordner/Spitz.djvu>
            """)
        )
        assertEquals(
            listOf("Scans/Buch (2).djvu", "Atlas (neu).djvu", "_scan.djvu", "Fett.djvu", "100% Wolle.djvu"),
            paths("- [Band 2](Scans/Buch (2).djvu)\n- [Neu](<Atlas (neu).djvu>)\n- _scan.djvu\n- **Fett.djvu**\n- 100% Wolle.djvu")
        )
    }

    @Test fun markdownFilesAreFound() {
        val base = TestSupport.dir()
        TestSupport.sample("ink.djvu", File(base, "Bände/Buch (2).djvu"))
        TestSupport.sample("ink.djvu", File(base, "a%20b.djvu"))
        val r = FileFinder.resolveMarkdown("- [B](B%C3%A4nde/Buch%20(2).djvu)\n- bände\\BUCH (2).DJVU\n- a%20b.djvu\n- fehlt.djvu", base)
        assertEquals(listOf("fehlt.djvu"), r.missing)
        assertEquals(setOf("buch (2).djvu", "a%20b.djvu"), r.found.mapTo(HashSet()) { it.name.lowercase() }) // Windows übernimmt die Schreibweise der Liste
        assertTrue(FileFinder.resolveMarkdown("- Buch.djvu", null).found.isEmpty(), "ohne Basisordner")
    }

    @Test fun fileHeaders() {
        val d = TestSupport.dir()
        assertEquals(Djvu.Header(1, false), Djvu.header(TestSupport.sample("ink.djvu", File(d, "a.djvu"))))
        assertEquals(Djvu.Header(3, false), Djvu.header(TestSupport.sample("book.djvu", File(d, "b.djvu"))))
        assertEquals(Djvu.Header(2, true), Djvu.header(TestSupport.sample("indirect/index.djvu", File(d, "c.djvu"))))
        assertNull(Djvu.header(File(d, "d.djvu").apply { writeText("AT&T") }))
        assertNull(Djvu.header(File(d, "e.djvu").apply { writeText("%PDF-1.4 …") }))
        assertNull(Djvu.header(File(d, "fehlt.djvu")))
    }

    @Test fun outputNames() {
        val d = TestSupport.dir()
        assertEquals("Buch", Output.baseName("Buch.djvu", d))
        assertEquals("Buch.v2", Output.baseName("Buch.v2.DJV", d))
        assertEquals("Buch.txt", Output.baseName("Buch.txt", d))
        val long = Output.baseName("書".repeat(200) + ".djvu", d)
        assertTrue(long.toByteArray().size <= 240 && long.isNotEmpty())
        fun move() = Output.moveToFreeName(Output.createTemp(d), d, "Buch").name
        assertEquals(listOf("Buch.pdf", "Buch (2).pdf", "Buch (3).pdf"), List(3) { move() })
        assertTrue(d.listFiles()!!.none { Output.isTemp(it) })
    }

    @Test fun pageRanges() {
        assertEquals("3, 7–9, 12", Processor.ranges(listOf(3, 7, 8, 9, 12)))
        assertEquals("1–2", Processor.ranges(listOf(1, 2)))
        assertEquals("", Processor.ranges(emptyList()))
    }

    @Test fun parallelJobs() {
        assertEquals(1, AppSettings(parallel = 8).parallel(1))
        assertEquals(4, AppSettings(parallel = 4).parallel(10))
        assertEquals(minOf(3, AppSettings.autoParallel), AppSettings().parallel(3))
        assertTrue(AppSettings.autoParallel in 1..8)
    }

    @Test fun queueAndResultsSurviveARestart() {
        val d = TestSupport.dir()
        val store = File(d, "queue.properties")
        InputRepository.init(store)
        val a = InputItem.of(TestSupport.sample("ink.djvu", File(d, "a.djvu")))
        val b = InputItem.of(TestSupport.sample("ink.djvu", File(d, "b.djvu")))
        val c = InputItem.of(TestSupport.sample("ink.djvu", File(d, "c.djvu")))
        assertEquals(3 to 1, InputRepository.add(listOf(a, b, c, a)))
        fun pdf(n: String) = File(d, n).apply { writeText("x") }
        val ra = ItemResult(ItemStatus.DONE, output = pdf("a ü;,.pdf"), pages = 7, bytes = 5_000_000_000, damaged = listOf(2, 3), missing = listOf("p;1,.djvu", "ä.djvu"))
        JobState.setResults(mapOf(
            a.id to ra, b.id to ItemResult(ItemStatus.DONE, output = pdf("b.pdf"), pages = 1), c.id to ItemResult(ItemStatus.DONE, output = pdf("c.pdf"), pages = 1)
        ))
        InputRepository.persist()
        File(d, "b.pdf").delete() // PDF gelöscht
        c.file.appendText("neu")  // DjVu-Datei geändert
        JobState.clearResults()
        InputRepository.init(store)
        assertEquals(listOf(a, b, c).map { it.id }, InputRepository.items.value.map { it.id })
        assertEquals(mapOf(a.id to ra), JobState.results.value)
    }

    @Test fun logPolicy() {
        val day = LogPolicy.FIRST_INSTALL_WINDOW_MS
        fun reason(now: Long, start: Long, minutes: Int = 1, permanent: Boolean = false, manual: Boolean = false) = LogPolicy.status(now, 1000, start, minutes, permanent, manual).reason
        assertEquals(LogPolicy.Reason.FIRST_INSTALL, reason(5000, 1000))
        assertEquals(LogPolicy.Reason.AFTER_START, reason(day + 40_000, day + 10_000))
        assertNull(reason(day + 90_000, day + 10_000))
        assertEquals(LogPolicy.Reason.MANUAL, reason(day * 3, day, manual = true))
        assertEquals(LogPolicy.Reason.PERMANENT, reason(day * 3, day, permanent = true))
        assertFalse(LogPolicy.status(day * 3, 1000, day * 3 - 1, 0, false, false).active)
    }

    @Test fun remainingTime() {
        val e = EtaEstimator()
        assertNull(e.update(500, 0.02))
        var last = 0L
        for (t in 2000L..50_000L step 500) last = e.update(t, t / 100_000.0)!!
        assertTrue(last in 45_000..55_000, "$last")
        assertEquals(0L, e.update(100_000, 1.0))
        assertEquals("01:15", formatDuration(75_000))
        assertEquals("1:02:05", formatDuration(3_725_000))
    }

    @Test fun textsInAllLanguages() {
        for (code in AppLanguage.codes) {
            AppLanguage.set(code)
            val p = Properties().apply { load(assertNotNull(LogicTest::class.java.getResourceAsStream("/i18n/$code.properties")).reader()) }
            for (k in p.stringPropertyNames()) {
                val v = p.getProperty(k)
                if (k == "placeholder_page") continue
                val args = Regex("""%(\d+)\$([sd])""").findAll(v).associate { it.groupValues[1].toInt() to it.groupValues[2] }
                val values = (1..(args.keys.maxOrNull() ?: 0)).map<Int, Any> { if (args[it] == "s") "x" else it }
                assertFalse('%' in (if (values.isEmpty()) v else Txt.get(k, *values.toTypedArray())).let { if (k == "percent") it.replaceFirst("%", "") else it }, "$code $k")
            }
            // Der Hinweis in der PDF: eigener Text nur, wenn die Schrift ihn darstellen kann
            val own = code in listOf("de", "en", "es", "fr", "pt")
            assertEquals(own, Decoder.placeholder() == p.getProperty("placeholder_page"), code)
            assertTrue("%d" in Decoder.placeholder())
        }
    }

    @Test fun damagedSettingsDoNotStopTheProgram() {
        val f = File(TestSupport.dir(), "queue.properties").apply { writeText("count=3\n0.path=/x/a.djvu\n0.size=abc\n0.result=;;\n2.path=/x/c.djvu\n2.result=!!;1;2;3\n") }
        InputRepository.init(f)
        assertEquals(2, InputRepository.items.value.size)
        assertTrue(JobState.results.value.isEmpty())
    }
}
