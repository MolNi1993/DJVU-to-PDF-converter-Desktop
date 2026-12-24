package io.github.djvutopdf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.Writer
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Erst vollständig schreiben, dann austauschen – ein Absturz hinterlässt nie eine halbe Datei. */
fun writeAtomically(target: File, write: (Writer) -> Unit) {
    target.parentFile?.mkdirs()
    val tmp = File(target.path + ".tmp")
    tmp.writer(Charsets.UTF_8).use(write)
    runCatching { Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
        .recoverCatching { Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING) }.getOrThrow()
}

/** Einstellungsdatei settings.properties. */
object Prefs {
    private val props = Properties()
    private var file: File? = null

    @Synchronized
    fun init(target: File = File(AppDirs.config, "settings.properties")) {
        props.clear()
        file = target
        runCatching { if (target.isFile) target.reader(Charsets.UTF_8).use { props.load(it) } }
    }

    @Synchronized
    fun string(key: String): String? = props.getProperty(key)

    fun put(key: String, value: String?) = putAll(mapOf(key to value))

    @Synchronized
    fun putAll(values: Map<String, String?>) {
        if (values.all { (k, v) -> props.getProperty(k) == v }) return
        values.forEach { (k, v) -> if (v == null) props.remove(k) else props.setProperty(k, v) }
        val f = file ?: return
        runCatching { writeAtomically(f) { props.store(it, null) } }.onFailure { DebugLog.error("Settings could not be saved", it) }
    }

    fun bool(key: String, default: Boolean) = string(key)?.toBooleanStrictOrNull() ?: default
    fun int(key: String, default: Int) = string(key)?.toIntOrNull() ?: default

    var logMinutes: Int
        get() = LogPolicy.clampMinutes(int("log_minutes", LogPolicy.DEFAULT_MINUTES))
        set(v) = put("log_minutes", LogPolicy.clampMinutes(v).toString())

    var logPermanent: Boolean
        get() = bool("log_permanent", false)
        set(v) = put("log_permanent", v.toString())

    var theme: ThemeMode
        get() = runCatching { ThemeMode.valueOf(string("theme") ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM)
        set(v) = put("theme", v.name)

}

/** Einstellungen der Umwandlung. */
data class AppSettings(
    /** Fester Ausgabeordner; null = jeweils der Ordner der Eingabedatei. */
    val outDir: File? = null,
    val includeSubfolders: Boolean = false,
    /** Dateien, die gleichzeitig umgewandelt werden; 0 = passend zum Prozessor. */
    val parallel: Int = 0,
) {
    fun parallel(files: Int) = (if (parallel > 0) parallel else autoParallel).coerceIn(1, files.coerceAtLeast(1))

    companion object {
        /** Die Hälfte der Prozessorkerne, höchstens 8 – der Rechner bleibt dabei benutzbar. */
        val autoParallel = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 8)
        val PARALLEL_CHOICES = listOf(0, 1, 2, 4, 8)
    }
}

object SettingsStore {
    private val _state = MutableStateFlow(AppSettings())
    val state: StateFlow<AppSettings> get() = _state
    val current: AppSettings get() = _state.value

    fun init() {
        _state.value = AppSettings(
            outDir = Prefs.string("out_dir")?.let(::File)?.takeIf { it.isAbsolute },
            includeSubfolders = Prefs.bool("subfolders", false),
            parallel = Prefs.int("parallel", 0).takeIf { it in AppSettings.PARALLEL_CHOICES } ?: 0,
        )
    }

    @Synchronized
    fun update(block: (AppSettings) -> AppSettings) {
        val n = block(_state.value)
        if (n == _state.value) return
        _state.value = n
        Prefs.putAll(mapOf("out_dir" to n.outDir?.path, "subfolders" to n.includeSubfolders.toString(), "parallel" to n.parallel.toString()))
    }
}
