package io.github.djvutopdf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.Base64

/**
 * Auftragsjournal: hält fest, welcher Auftrag läuft, welche Dateien schon fertig sind und welche Ausgabedatei
 * gerade geschrieben wird.
 *
 * Endet das Programm mitten im Auftrag (Stromausfall, Herunterfahren, Absturz), kann der Auftrag beim nächsten Start
 * fortgesetzt werden:
 *  - fertige Dateien werden übersprungen (keine Duplikate „… (2).pdf“),
 *  - eine halb geschriebene Ausgabedatei wird gelöscht,
 *  - der Rest wird mit „Fortsetzen“ neu gestartet.
 *
 * Bricht der Benutzer selbst ab (Stopp, Beenden, Zurücksetzen) oder endet der Auftrag normal, wird das Journal gelöscht.
 *
 * Jede Zeile von job.log ist ein Ereignis, neue werden nur angehängt: S Startzeit · I Datei · W vorläufige Ausgabe ·
 * D Datei, Ergebnis.
 */
object JobJournal {
    /** Ein unterbrochener Auftrag, der fortgesetzt werden kann. */
    data class Interrupted(val total: Int, val done: Int, val open: Int, val startedAt: Long)

    private val _interrupted = MutableStateFlow<Interrupted?>(null)
    val interrupted: StateFlow<Interrupted?> get() = _interrupted

    private var file: File? = null
    @Volatile private var active = false

    private fun enc(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())
    private fun dec(s: String) = String(Base64.getDecoder().decode(s))

    fun init(target: File = File(AppDirs.config, "job.log")) {
        file = target
        active = false
        _interrupted.value = null
    }

    // ------------------------------------------------------------------ während des Auftrags

    @Synchronized
    fun begin(ids: List<String>) {
        _interrupted.value = null
        active = true
        write { f -> writeAtomically(f) { w -> w.write("S ${System.currentTimeMillis()}\n"); ids.forEach { w.write("I ${enc(it)}\n") } } }
    }

    /** Vorläufige Ausgabedatei wird geschrieben. */
    fun writing(tmp: File) = append("W ${enc(tmp.path)}")

    /** Datei fertig: Ergebnis merken, damit sie beim Fortsetzen übersprungen wird. */
    fun done(id: String, r: ItemResult) = append("D ${enc(id)} ${enc(InputRepository.encode(r))}")

    /** Auftrag zu Ende, Hinweis verworfen oder alles zurückgesetzt. */
    @Synchronized
    fun clear() {
        active = false
        write { it.delete() }
        _interrupted.value = null
    }

    @Synchronized
    private fun append(line: String) { if (active) write { it.appendText(line + "\n") } }

    private fun write(block: (File) -> Unit) { file?.let { f -> runCatching { block(f) }.onFailure { DebugLog.error("Job journal not writable", it) } } }

    // ------------------------------------------------------------------ beim Programmstart

    /** Gab es beim letzten Mal einen laufenden Auftrag? Dann aufräumen, fertige Ergebnisse zeigen und Fortsetzen anbieten. */
    @Synchronized
    fun recover() {
        val f = file?.takeIf { it.isFile } ?: return
        var started = 0L
        val ids = ArrayList<String>()
        val done = LinkedHashMap<String, ItemResult>()
        val temps = ArrayList<File>()
        runCatching { f.readLines() }.getOrDefault(emptyList()).forEach { line ->
            runCatching { // eine abgeschnittene letzte Zeile ist kein Problem
                val p = line.split(' ')
                when (p[0]) {
                    "S" -> started = p[1].toLong()
                    "I" -> ids += dec(p[1])
                    "W" -> temps += File(dec(p[1]))
                    "D" -> InputRepository.decode(dec(p[2]))?.let { done[dec(p[1])] = it }
                }
            }
        }
        temps.filter { Output.isTemp(it) && it.isFile }.forEach { DebugLog.line("Incomplete output of an interrupted job deleted (${it.delete()}): ${it.path}") }
        val known = InputRepository.items.value.mapTo(HashSet()) { it.id }
        JobState.setResults(done.filterKeys { it in known })
        InputRepository.persist()
        val open = ids.count { it in known && it !in done }
        DebugLog.line("Interrupted job found: ${done.size} of ${ids.size} finished, $open open")
        if (open == 0) clear() else _interrupted.value = Interrupted(ids.size, ids.count { it in done }, open, started)
    }
}
