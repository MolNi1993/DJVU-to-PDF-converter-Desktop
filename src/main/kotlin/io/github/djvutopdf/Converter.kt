package io.github.djvutopdf

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Dateien, für die es keinen beschreibbaren Ausgabeordner gibt. */
data class AccessProblem(
    val items: List<InputItem>, val folders: List<File>,
    /** true: der fest gewählte Ausgabeordner fehlt oder ist schreibgeschützt; sonst sind es Ordner der Eingabedateien. */
    val chosenFolder: Boolean,
    /** Der Auftrag sollte auch bereits fertige Dateien noch einmal umwandeln. */
    val again: Boolean,
)

/** Steuerung des Hauptfensters. Alle Aufrufe kommen aus dem Fenster-Thread; [scope] läuft ebenfalls dort. */
class Converter(private val scope: CoroutineScope) {
    /** Kurze Meldung am unteren Rand. */
    var message by mutableStateOf<String?>(null)
    /** Laufende Suche nach Dateien. */
    var busy by mutableStateOf(false); private set
    var access by mutableStateOf<AccessProblem?>(null)
    /** Alle Dateien der Warteschlange sind schon fertig: Rückfrage, ob noch einmal umgewandelt werden soll. */
    var askAgain by mutableStateOf(false)
    /** Markdown-Liste aus einer Datei, die ins Fenster gezogen wurde. */
    var droppedList by mutableStateOf<File?>(null)

    private val running get() = JobRunner.running

    // ------------------------------------------------------------------ Eingaben

    /** Nimmt DjVu-Dateien, Ordner und Markdown-Listen an (Auswahl, Hineinziehen, „Öffnen mit“). */
    fun add(files: List<File>) {
        if (files.isEmpty() || running) return
        scope.launch {
            busy = true
            try {
                val problems = ArrayList<String>()
                val found = withContext(Dispatchers.IO) {
                    files.flatMap { f ->
                        if (!f.isDirectory) return@flatMap if (Djvu.isDjvu(f.name)) listOf(InputItem.of(f)) else emptyList()
                        try { FileFinder.list(f, SettingsStore.current.includeSubfolders) } catch (e: Exception) {
                            DebugLog.error("Folder not readable: $f", e)
                            problems += Txt.get("err_generic", e.brief())
                            emptyList()
                        }
                    }
                }
                val lists = files.filter { it.isFile && it.extension.lowercase() in listOf("md", "markdown", "txt") }
                if (found.isNotEmpty()) report(InputRepository.add(found))
                else if (problems.isNotEmpty()) message = problems.first()
                else if (files.any { it.isDirectory }) message = Txt.get("input_folder_none")
                else if (lists.isEmpty()) message = Txt.get("input_no_djvu")
                lists.firstOrNull()?.let { droppedList = it }
            } finally { busy = false }
        }
    }

    fun addResolved(list: List<InputItem>) = report(InputRepository.add(list))

    private fun report(r: Pair<Int, Int>) { message = Txt.get("input_added", r.first, r.second) }

    fun remove(item: InputItem) {
        if (running) return
        JobState.removeResult(item.id)
        InputRepository.remove(item.id)
    }

    /** Warteschlange, Ergebnisse und Ausgabeordner zurücksetzen; fertige PDFs, Sprache und Protokoll-Einstellungen bleiben. */
    fun reset() {
        if (running) return
        DebugLog.line("Reset")
        JobState.clearResults()
        InputRepository.clear()
        JobState.progress.value = Progress()
        JobJournal.clear()
        SettingsStore.update { it.copy(outDir = null) }
        access = null
    }

    // ------------------------------------------------------------------ Einstellungen

    fun chooseOutDir(dir: File?) {
        SettingsStore.update { it.copy(outDir = dir) }
        DebugLog.line("Output folder: ${dir?.path ?: "next to each input file"}")
        access?.let { start(again = it.again) }
    }

    // ------------------------------------------------------------------ Start / Stopp

    /**
     * Prüft die Ausgabeordner und startet den Auftrag.
     * @param again auch bereits fertige Dateien noch einmal umwandeln
     * @param skipUnwritable Dateien ohne beschreibbaren Ausgabeordner überspringen
     */
    fun start(again: Boolean = false, skipUnwritable: Boolean = false) {
        if (running || busy) return
        val all = InputRepository.items.value
        if (all.isEmpty()) { message = Txt.get("start_nothing"); return }
        val results = JobState.results.value
        val todo = if (again) all else all.filter { results[it.id]?.status != ItemStatus.DONE }
        if (todo.isEmpty()) { askAgain = true; return }
        val s = SettingsStore.current
        scope.launch {
            busy = true
            val bad = try {
                withContext(Dispatchers.IO) { todo.map { Output.folderFor(it, s) }.distinct().filterNot(Output::isWritable).toSet() }
            } finally { busy = false }
            val (skip, run) = todo.partition { Output.folderFor(it, s) in bad }
            // Fehlt schon die Eingabedatei samt Ordner, hilft kein anderer Ausgabeordner: Das meldet der Auftrag bei der Datei
            val (gone, blocked) = skip.partition { s.outDir == null && !it.file.exists() }
            if (blocked.isNotEmpty() && !skipUnwritable) {
                DebugLog.line("No write access for ${blocked.size} file(s): $bad")
                access = AccessProblem(blocked, bad.toList(), s.outDir != null, again)
                return@launch
            }
            access = null
            val keep = (run + gone).mapTo(HashSet()) { it.id }
            val list = todo.filter { it.id in keep }
            if (list.isEmpty()) { message = Txt.get("start_nothing"); return@launch }
            JobRunner.start(list, s)
        }
    }

    fun stop() = JobRunner.cancel()
}
