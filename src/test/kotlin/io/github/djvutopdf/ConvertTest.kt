package io.github.djvutopdf

import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Umwandlung einzelner Dateien mit dem echten Umwandlungsprogramm. */
class ConvertTest {
    @BeforeTest fun init() = TestSupport.init()

    private class Events : Decoder.Sink {
        val parts = ArrayList<String>()
        val pages = ArrayList<Int>()
        val lines = ArrayList<String>()
        override fun progress(page: Int, pages: Int, within: Double) { this.pages += page; check(page in 1..pages && within in 0.0..1.0) }
        override fun component(name: String) { parts += name }
        override fun log(line: String) { lines += line }
    }

    private val dir = TestSupport.dir()
    private val pdf = File(dir, "Ausgabe ä 书.pdf")
    private fun convert(f: File, e: Decoder.Sink = Events()) = Decoder.convert(f, pdf, "Titel „ä“ 书", Decoder.placeholder(), e)
    private fun titles(n: PDOutlineNode): List<Any> = n.children().map { if (it.hasChildren()) listOf(it.title, titles(it)) else it.title }

    @Test fun textOutlineRotationAndColours() {
        val r = convert(TestSupport.sample("book.djvu", File(dir, "Büch 书 #1 100% & co.djvu")))
        assertEquals(Decoder.Summary(3, 2, 10, 4, pdf.length(), emptyList()), r)
        PDDocument.load(pdf).use { d ->
            assertEquals("Titel „ä“ 书", d.documentInformation.title)
            assertEquals(AppInfo.TITLE, d.documentInformation.producer)
            assertEquals(listOf(0, 270, 0), d.pages.map { it.rotation })
            d.pages.forEach { assertEquals(432f, it.mediaBox.width); assertEquals(576f, it.mediaBox.height) }
            // Auf der gedrehten Seite steht die Schrift senkrecht, PDFBox liefert sie Zeichen für Zeichen
            val text = PDFTextStripper().getText(d).filterNot(Char::isWhitespace)
            listOf("ErstesKapitel", "GrüßeausKöln", "roterText", "ZweitesKapitel").forEach { assertTrue(it in text, "$it fehlt in $text") }
            val o = d.documentCatalog.documentOutline
            assertEquals(listOf(listOf("Erstes Kapitel", listOf("Köln")), "Zweites Kapitel", "Leere Seite"), titles(o))
            assertEquals(listOf(0, 1, 2), o.children().map { d.pages.indexOf(it.findDestinationPage(d)) })
            // Farbe und Schwärze wie im Original; die leere Seite ist weiß
            val img = PDFRenderer(d).renderImageWithDPI(0, 150f)
            fun has(y: IntRange, match: (Int, Int, Int) -> Boolean) = y.any { yy -> (80..700).any { x -> img.getRGB(x, yy).let { match(it shr 16 and 255, it shr 8 and 255, it and 255) } } }
            assertTrue(has(120..190) { a, b, c -> a < 60 && b < 60 && c < 60 }, "schwarz")
            assertTrue(has(340..410) { a, b, c -> a > 150 && b < 90 && c < 90 }, "rot")
            assertFalse(has(120..190) { a, b, c -> a > 150 && b < 90 && c < 90 })
            val blank = PDFRenderer(d).renderImageWithDPI(2, 20f)
            assertTrue((0 until blank.width).all { x -> (0 until blank.height).all { y -> blank.getRGB(x, y) and 0xFFFFFF == 0xFFFFFF } })
        }
    }

    /** Beim Verkleinern glätten PDF-Programme die Ränder jeder Maske; große Farbflächen müssen deshalb vor der Schrift stehen. */
    @Test fun largeColourAreasAreDrawnBeforeLetters() {
        convert(TestSupport.sample("areas.djvu", File(dir, "areas.djvu")))
        PDDocument.load(pdf).use { d ->
            val res = d.getPage(0).resources
            val order = Regex("/(M\\d+) Do").findAll(d.getPage(0).contents.readBytes().decodeToString()).map { it.groupValues[1] }.toList()
            assertTrue(order.size >= 2)
            val sizes = order.map { n -> res.getXObject(COSName.getPDFName(n)).cosObject.let { it.getInt("Width") * it.getInt("Height") } }
            assertEquals(sizes.max(), sizes.first(), "$sizes")
            // In einem Fünftel der Größe bleibt die dunkle Schrift auf der farbigen Fläche dunkel
            val img = PDFRenderer(d).renderImageWithDPI(0, 60f)
            val darkest = (0 until img.width).minOf { x -> (0 until img.height).minOf { y -> img.getRGB(x, y).let { (it shr 16 and 255) + (it shr 8 and 255) + (it and 255) } } }
            assertTrue(darkest < 200, "$darkest")
        }
    }

    @Test fun photosAndSeveralPages() {
        val e = Events()
        val r = convert(TestSupport.sample("album.djvu", File(dir, "album.djvu")), e)
        assertEquals(2, r.pages)
        assertTrue(r.damaged.isEmpty())
        assertTrue(e.parts.isEmpty())
        assertTrue(e.lines.any { "PAGE 2/2" in it })
        PDDocument.load(pdf).use { assertEquals(2, it.numberOfPages) }
    }

    @Test fun indirectDocuments() {
        val names = listOf("index.djvu", "color.djvu", "ink.djvu")
        names.forEach { TestSupport.sample("indirect/$it", File(dir, "ganz/$it")) }
        val e = Events()
        assertTrue(convert(File(dir, "ganz/index.djvu"), e).damaged.isEmpty())
        assertEquals(setOf("color.djvu", "ink.djvu"), e.parts.toSet())
        assertEquals(e.parts, Decoder.components(File(dir, "ganz/index.djvu")))
        // Eine Seitendatei fehlt: Hinweisseite statt Abbruch
        names.dropLast(1).forEach { TestSupport.sample("indirect/$it", File(dir, "halb/$it")) }
        val r = convert(File(dir, "halb/index.djvu"))
        assertEquals(2 to 1, r.pages to r.damaged.size)
        PDDocument.load(pdf).use { d -> assertTrue("Seite ${r.damaged[0]} konnte nicht gelesen werden" in PDFTextStripper().getText(d)) }
    }

    @Test fun foldersListADocumentOnlyOnce() {
        listOf("index.djvu", "color.djvu", "ink.djvu").forEach { TestSupport.sample("indirect/$it", File(dir, "o/$it")) }
        TestSupport.sample("book.djvu", File(dir, "o/Eigenes Buch.DJVU"))
        TestSupport.sample("book.djvu", File(dir, "o/tief/Noch eins.djv"))
        File(dir, "o/Notiz.txt").writeText("x")
        assertEquals(listOf("Eigenes Buch.DJVU", "index.djvu"), FileFinder.list(File(dir, "o"), false).map { it.name })
        assertEquals(listOf("Eigenes Buch.DJVU", "index.djvu", "Noch eins.djv"), FileFinder.list(File(dir, "o"), true).map { it.name })
        // Ohne Indexdatei sind es einzelne Dokumente
        File(dir, "o/index.djvu").delete()
        assertEquals(3, FileFinder.list(File(dir, "o"), false).size)
    }

    @Test fun damagedFilesKeepTheirPageCount() {
        val f = TestSupport.sample("album.djvu", File(dir, "kaputt.djvu"))
        val b = f.readBytes()
        b.fill(0, b.size * 2 / 5, b.size)
        f.writeBytes(b)
        val r = convert(f)
        assertEquals(2, r.pages)
        assertTrue(r.damaged.isNotEmpty())
        PDDocument.load(pdf).use { assertEquals(2, it.numberOfPages) }
    }

    @Test fun unreadableFiles() {
        fun fails(name: String, content: ByteArray) = assertFailsWith<UserException>(name) { convert(File(dir, name).apply { writeBytes(content) }) }.message!!
        for ((n, c) in listOf("leer.djvu" to "", "text.djvu" to "Hallo Welt, das ist kein DjVu.", "kopf.djvu" to "AT&TFORM", "pdf.djvu" to "%PDF-1.4\n%%EOF"))
            assertTrue(fails(n, c.toByteArray()).startsWith(Txt.get("err_format")), n)
        assertEquals(false, pdf.exists())
        assertFailsWith<UserException> { convert(File(dir, "fehlt.djvu")) }
    }

    /** Zufällig veränderte Dateien: Es darf eine Meldung geben, aber nie einen Hänger oder eine kaputte PDF. */
    @Test fun randomDamage() {
        val rnd = java.util.Random(7)
        var ok = 0
        for (name in listOf("book.djvu", "album.djvu", "color.djvu", "ink.djvu")) repeat(12) { n ->
            val f = TestSupport.sample(name, File(dir, "r.djvu"))
            val b = f.readBytes()
            repeat(1 + n) { b[16 + rnd.nextInt(b.size - 16)] = rnd.nextInt(256).toByte() }
            f.writeBytes(if (n % 4 == 3) b.copyOf(b.size * (1 + rnd.nextInt(9)) / 10) else b)
            pdf.delete()
            try {
                val r = convert(f)
                PDDocument.load(pdf).use { assertEquals(r.pages, it.numberOfPages) }
                assertEquals(r.bytes, pdf.length())
                ok++
            } catch (e: UserException) { assertTrue(e.message!!.isNotBlank()) }
        }
        assertTrue(ok > 5, "$ok")
    }

    @Test fun cancelling() {
        val f = TestSupport.sample("album.djvu", File(dir, "album.djvu"))
        assertFailsWith<CancelledException> { Decoder.convert(f, pdf, "", "", Events()) { true } }
    }
}
