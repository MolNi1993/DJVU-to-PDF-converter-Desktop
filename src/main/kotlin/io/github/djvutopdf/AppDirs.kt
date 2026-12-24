package io.github.djvutopdf

import java.io.File

/**
 * Ordner des Programms je Betriebssystem.
 *
 *  - Windows: %LOCALAPPDATA%\DJVU to PDF
 *  - Linux:   Einstellungen in ~/.config, Protokolle in ~/.local/state, Zwischendateien in ~/.cache (XDG-Vorgaben)
 *  - portable Windows-Ausgabe (Datei „portable.txt“ neben dem Programm): alles im Unterordner „data“
 */
object AppDirs {
    val isWindows: Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows")

    /** Programmordner; der Starter übergibt ihn. Fehlt er (Start aus der Entwicklungsumgebung), ist er null. */
    val programDir: File? = System.getProperty("djvutopdf.home")?.let(::File)?.takeIf { it.isDirectory }

    // Linux: $HOME hat Vorrang (Java liest sonst nur /etc/passwd)
    private val home = File((if (isWindows) null else env("HOME")) ?: System.getProperty("user.home").orEmpty())
    private val portable: File? = programDir?.takeIf { File(it, "portable.txt").isFile }?.let { File(it, "data") }

    /** Nur für Tests: alle Ordner unterhalb dieses Ordners. */
    private val override: File? = System.getProperty("djvutopdf.data")?.let(::File)

    private fun env(name: String) = System.getenv(name)?.takeIf { it.isNotBlank() }

    private fun pick(sub: String, xdg: String, fallback: String): File {
        val base = override ?: portable
        val dir = when {
            base != null -> if (sub.isEmpty()) base else File(base, sub)
            isWindows -> File(env("LOCALAPPDATA")?.let(::File) ?: File(home, "AppData/Local"), "DJVU to PDF")
                .let { if (sub.isEmpty()) it else File(it, sub) }
            else -> File(env(xdg)?.let(::File)?.takeIf { it.isAbsolute } ?: File(home, fallback), "djvu-to-pdf")
        }
        dir.mkdirs()
        return dir
    }

    val config: File by lazy { pick("", "XDG_CONFIG_HOME", ".config") }
    val logs: File by lazy { if (isWindows || override != null) pick("logs", "", "") else File(pick("", "XDG_STATE_HOME", ".local/state"), "logs").apply { mkdirs() } }
    val temp: File by lazy { pick("temp", "XDG_CACHE_HOME", ".cache") }

    /** Pfad ohne den Benutzernamen – für das Protokoll. */
    fun redact(text: String): String =
        listOf(home.path, System.getProperty("user.home").orEmpty()).filter { it.length >= 4 }.fold(text) { t, h -> t.replace(h, "~") }

    /** Übrig gebliebene Zwischendateien eines abgestürzten Laufs entfernen. */
    fun cleanTemp() { temp.listFiles { f -> f.isDirectory && f.name.startsWith("job-") }?.forEach { it.deleteRecursively() } }
}
