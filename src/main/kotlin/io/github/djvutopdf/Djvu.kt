package io.github.djvutopdf

import java.io.DataInputStream
import java.io.File

/** Was sich dem Dateikopf eines DjVu-Dokuments ansehen lässt, ohne es zu öffnen. */
object Djvu {
    fun isDjvu(name: String) = name.endsWith(".djvu", ignoreCase = true) || name.endsWith(".djv", ignoreCase = true)

    /**
     * @param parts Zahl der Bestandteile. Das sind die Seiten und dazu meist einige gemeinsame Wörterbücher – als Schätzung des
     *   Umfangs genügt das.
     * @param indirect Die Seiten liegen in eigenen Dateien neben dieser Indexdatei.
     */
    data class Header(val parts: Int, val indirect: Boolean)

    /** Kopf der Datei oder null, wenn es keine DjVu-Datei ist. */
    fun header(file: File): Header? = runCatching {
        DataInputStream(file.inputStream().buffered()).use { s ->
            if (s.readInt() != tag("AT&T") || s.readInt() != tag("FORM")) return null
            s.readInt()
            when (s.readInt()) {
                tag("DJVU") -> Header(1, false)
                tag("DJVM") -> {
                    if (s.readInt() != tag("DIRM")) return Header(1, false)
                    s.readInt()
                    val flags = s.readUnsignedByte()
                    Header(s.readUnsignedShort().coerceAtLeast(1), flags and 0x80 == 0)
                }
                else -> null
            }
        }
    }.getOrNull()

    private fun tag(s: String) = s.fold(0) { n, c -> (n shl 8) or c.code }
}
