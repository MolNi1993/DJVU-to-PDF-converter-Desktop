package io.github.djvutopdf

import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/**
 * Ausgabedateien. Geschrieben wird unter einem vorläufigen Namen im Zielordner; erst die fertige Datei bekommt ihren
 * richtigen Namen. Vorhandene Dateien werden nie überschrieben.
 */
object Output {
    private const val TEMP_PREFIX = ".djvu-to-pdf-"
    /** Linux begrenzt Dateinamen auf 255 Bytes; Luft für „ (99).pdf“. */
    private const val MAX_BYTES = 240
    /** Windows: Explorer und viele PDF-Programme öffnen nur Pfade unter 260 Zeichen. */
    private const val MAX_WINDOWS_PATH = 249

    fun folderFor(item: InputItem, settings: AppSettings): File = settings.outDir ?: item.file.absoluteFile.parentFile

    /** Name der Ausgabedatei ohne Endung. */
    fun baseName(sourceName: String, dir: File): String {
        val base = stem(sourceName)
        // Liegt schon der Ordner über der Grenze, hilft ein kurzer Name nicht mehr
        val room = if (AppDirs.isWindows) (MAX_WINDOWS_PATH - dir.path.length).takeIf { it >= 8 } else null
        return cut(base, room ?: Int.MAX_VALUE, MAX_BYTES)
    }

    /** Dateiname ohne „.djvu“ bzw. „.djv“. */
    fun stem(name: String) = if (Djvu.isDjvu(name)) name.substringBeforeLast('.').ifEmpty { name } else name

    /** Kürzt auf höchstens [maxChars] Zeichen und [maxBytes] Bytes (UTF-8), ohne ein Zeichen zu zerschneiden. */
    fun cut(s: String, maxChars: Int, maxBytes: Int): String {
        var chars = 0
        var bytes = 0
        while (chars < s.length) {
            val cp = s.codePointAt(chars)
            val n = Character.charCount(cp)
            val b = when { cp < 0x80 -> 1; cp < 0x800 -> 2; cp < 0x10000 -> 3; else -> 4 }
            if (chars + n > maxChars || bytes + b > maxBytes) break
            chars += n
            bytes += b
        }
        return if (chars == s.length) s else s.substring(0, chars).trimEnd('.', ' ')
    }

    /** Lässt sich in [dir] eine Datei anlegen? Nur ein Versuch gibt unter Windows eine verlässliche Antwort. */
    fun isWritable(dir: File): Boolean = dir.isDirectory && try {
        Files.deleteIfExists(createTemp(dir))
        true
    } catch (e: IOException) {
        DebugLog.line("No write access to $dir: ${e.javaClass.simpleName}")
        false
    }

    /** Vorläufige Datei im Zielordner, damit das Umbenennen am Ende auf demselben Laufwerk geschieht. */
    fun createTemp(dir: File): Path {
        var n = System.nanoTime()
        while (true) try { return Files.createFile(dir.toPath().resolve("$TEMP_PREFIX${(n++).toString(36)}.tmp")) } catch (e: FileAlreadyExistsException) { continue }
    }

    fun isTemp(f: File) = f.name.startsWith(TEMP_PREFIX) && f.name.endsWith(".tmp")

    /** Gibt der fertigen Datei den ersten freien Namen: „Buch.pdf“, „Buch (2).pdf“ … */
    @Synchronized // mehrere Umwandlungen können gleichzeitig fertig werden
    fun moveToFreeName(tmp: Path, dir: File, base: String): File {
        // Vor dem Umbenennen wirklich auf den Datenträger schreiben (USB-Sticks, Stromausfall)
        runCatching { FileChannel.open(tmp, StandardOpenOption.WRITE).use { it.force(true) } }
        val names = sequenceOf("$base.pdf") + generateSequence(2) { it + 1 }.map { "$base ($it).pdf" }
        for (name in names) {
            val f = File(dir, name)
            if (Files.exists(f.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) continue
            try { Files.move(tmp, f.toPath()); return f } catch (e: FileAlreadyExistsException) { continue }
        }
        error("no free file name")
    }
}
