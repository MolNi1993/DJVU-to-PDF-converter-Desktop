package io.github.djvutopdf

import java.util.Properties

/** Name, Version und Adresse des Programms; die Version kommt beim Bauen aus gradle.properties. */
object AppInfo {
    /** Name für Dateien, Ordner und das Betriebssystem. */
    const val NAME = "DJVU to PDF"
    /** Name in der Oberfläche, wie auf dem Telefon. */
    const val TITLE = "DJVU → PDF"
    const val DEFAULT_LANGUAGE = "en"

    val version: String by lazy {
        Properties().apply {
            AppInfo::class.java.getResourceAsStream("/version.properties")?.use { load(it) }
        }.getProperty("version", "dev")
    }
}
