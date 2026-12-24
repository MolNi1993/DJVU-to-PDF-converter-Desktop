package io.github.djvutopdf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.FileSystemException
import java.nio.file.NoSuchFileException

/** Größe und Änderungszeit einer Datei; ändern sie sich, gilt ein früheres Ergebnis nicht mehr. */
data class FileStamp(val size: Long, val modified: Long) {
    companion object { fun of(f: File) = FileStamp(f.length(), f.lastModified()) }
}

/** Eine ausgewählte Eingabedatei. [size] ist -1, wenn sie beim Hinzufügen nicht lesbar war. */
data class InputItem(val file: File, val size: Long) {
    /** Windows unterscheidet bei Dateinamen nicht zwischen Groß- und Kleinschreibung. */
    val id: String = if (AppDirs.isWindows) file.path.lowercase() else file.path
    val name: String get() = file.name
    val folder: String get() = file.parent.orEmpty()

    companion object {
        fun of(f: File): InputItem {
            val abs = f.absoluteFile.toPath().normalize().toFile()
            return InputItem(abs, if (abs.isFile) abs.length() else -1)
        }
    }
}

enum class ItemStatus { PENDING, CONVERTING, DONE, FAILED, CANCELLED }

data class ItemResult(
    val status: ItemStatus,
    val message: String? = null,
    val output: File? = null,
    val pages: Int = 0,
    /** Größe der PDF. */
    val bytes: Long = 0,
    /** Seiten (ab 1), die nicht lesbar waren und durch Hinweisseiten ersetzt sind. */
    val damaged: List<Int> = emptyList(),
    /** Fehlende Begleitdateien eines indirekten Dokuments. */
    val missing: List<String> = emptyList(),
)

/** Stand einer Datei, die gerade umgewandelt wird. */
data class FileProgress(val page: Int = 0, val pages: Int = 0, val fraction: Float = 0f)

enum class Phase { IDLE, RUNNING, DONE, CANCELLED }

data class Progress(
    val running: Boolean = false,
    val phase: Phase = Phase.IDLE,
    val fraction: Float = 0f,
    val startedAt: Long = 0L,
    val elapsedMs: Long = 0L,
    val remainingMs: Long? = null,
    /** Uhrzeit der letzten Aktualisierung. */
    val emittedAt: Long = 0L,
    val fileCount: Int = 0,
    /** Dateien, die gerade umgewandelt werden (Kennung → Stand), in der Reihenfolge ihres Beginns. */
    val active: Map<String, FileProgress> = emptyMap(),
    val okCount: Int = 0,
    val failCount: Int = 0,
)

/** Gemeinsamer Zustand von Oberfläche und Auftrag. */
object JobState {
    val progress = MutableStateFlow(Progress())
    private val _results = MutableStateFlow<Map<String, ItemResult>>(emptyMap())
    val results: StateFlow<Map<String, ItemResult>> get() = _results

    @Volatile var cancelRequested = false

    fun setResult(id: String, r: ItemResult) = _results.update { it + (id to r) }
    fun setResults(more: Map<String, ItemResult>) = _results.update { it + more }
    fun clearResults() { _results.value = emptyMap() }
    fun removeResult(id: String) = _results.update { it - id }
    fun removeWhere(drop: (ItemResult) -> Boolean) = _results.update { all -> all.filterValues { !drop(it) } }
}

/** Fehler mit fertigem Text in der Oberflächensprache. */
open class UserException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Verständlicher Fehlertext in der Oberflächensprache. */
fun Throwable.userText(): String = when (this) {
    is UserException -> message!!
    is OutOfMemoryError -> Txt.get("err_memory")
    is NoSuchFileException, is FileNotFoundException -> Txt.get("err_input_unreadable")
    is AccessDeniedException -> Txt.get("err_no_access")
    else -> brief()
}

/** Kurzer Fehlertext mit Pfad und Grund, z. B. „/daten/x.txt – AccessDenied“. */
fun Throwable.brief(): String =
    if (this is FileSystemException && file != null) "${Txt.iso(file)} – ${reason?.takeIf { it.isNotBlank() } ?: javaClass.simpleName.removeSuffix("Exception")}"
    else message?.takeIf { it.isNotBlank() } ?: javaClass.simpleName
