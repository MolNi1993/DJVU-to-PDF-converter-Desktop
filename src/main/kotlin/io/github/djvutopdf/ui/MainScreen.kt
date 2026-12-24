package io.github.djvutopdf.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.djvutopdf.AppDirs
import io.github.djvutopdf.AppInfo
import io.github.djvutopdf.AppLanguage
import io.github.djvutopdf.Converter
import io.github.djvutopdf.FileProgress
import io.github.djvutopdf.Processor
import io.github.djvutopdf.DebugLog
import io.github.djvutopdf.DesktopIntegration
import io.github.djvutopdf.InputItem
import io.github.djvutopdf.InputRepository
import io.github.djvutopdf.ItemResult
import io.github.djvutopdf.ItemStatus
import io.github.djvutopdf.JobJournal
import io.github.djvutopdf.JobRunner
import io.github.djvutopdf.JobState
import io.github.djvutopdf.Phase
import io.github.djvutopdf.Progress
import io.github.djvutopdf.SettingsStore
import io.github.djvutopdf.ThemeMode
import io.github.djvutopdf.brief
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI

/** Verbindung zwischen Fensterrahmen (Tastatur, Schließen, zweiter Programmstart) und Inhalt. */
class WindowLink {
    /** Tastenkürzel; true = verarbeitet. */
    var onShortcut: (key: Key, ctrl: Boolean, shift: Boolean) -> Boolean = { _, _, _ -> false }
    /** Nimmt Dateien von außen an („Öffnen mit“, zweiter Programmstart); null = gerade nicht möglich. */
    var sink: ((List<File>) -> Unit)? = null
        set(v) { field = v; if (v != null && waiting.isNotEmpty()) { val w = waiting; waiting = emptyList(); v(w) } }
    private var waiting: List<File> = emptyList()

    /** Dateien hinzufügen – während der Sprachwahl oder eines Auftrags warten sie, bis es weitergeht. */
    fun open(files: List<File>) { if (files.isNotEmpty()) sink?.invoke(files) ?: run { waiting = waiting + files } }
    /** Schließen des Fensters: fragt nach, solange ein Auftrag läuft. */
    var requestExit: () -> Unit = {}
}

/** Fenster, die sich über dem Hauptfenster öffnen. */
enum class Overlay { NONE, SETTINGS, LOGS, HELP, ABOUT, MARKDOWN, RESET, EXIT, EXITING }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MainScreen(
    converter: Converter, pickers: Pickers, link: WindowLink, theme: ThemeMode, onTheme: (ThemeMode) -> Unit, onExit: () -> Unit, onLanguage: (String) -> Unit,
    /** Nur für Kontrollbilder. */
    startWith: Overlay = Overlay.NONE
) {
    val scope = rememberCoroutineScope()
    val items by InputRepository.items.collectAsState()
    val settings by SettingsStore.state.collectAsState()
    val results by JobState.results.collectAsState()
    val progress by JobState.progress.collectAsState()
    val interrupted by JobJournal.interrupted.collectAsState()
    val running = progress.running
    val snackbar = remember { SnackbarHostState() }
    var overlay by remember { mutableStateOf(startWith) }
    var logToView by remember { mutableStateOf<File?>(null) }
    var pickerOpen by remember { mutableStateOf(false) }

    LaunchedEffect(converter.message) {
        val m = converter.message ?: return@LaunchedEffect
        snackbar.showSnackbar(m)
        if (converter.message == m) converter.message = null
    }

    /** Immer nur ein Dialog des Betriebssystems zur selben Zeit. */
    fun pick(block: suspend () -> Unit) {
        if (pickerOpen || JobRunner.running) return
        pickerOpen = true
        scope.launch { try { block() } finally { pickerOpen = false } }
    }
    fun pickFiles() = pick { converter.add(pickers.documents()) }
    fun pickFolder() = pick { pickers.folder(tr("input_folder"), null)?.let { converter.add(listOf(it)) } }
    fun pickOutput() = pick { pickers.folder(tr("output_folder"), settings.outDir ?: items.firstOrNull()?.file?.parentFile)?.let(converter::chooseOutDir) }
    fun saveLog(f: File) {
        if (pickerOpen) return
        pickerOpen = true
        scope.launch {
            try {
                val target = pickers.saveText(f.name) ?: return@launch
                val r = withContext(Dispatchers.IO) { runCatching { f.copyTo(target, overwrite = true) } }
                converter.message = r.fold({ tr("logs_exported") }, { tr("err_generic", it.brief()) })
            } finally { pickerOpen = false }
        }
    }

    // ---- Fenster ----
    LaunchedEffect(converter.droppedList) { if (converter.droppedList != null) overlay = Overlay.MARKDOWN }
    val anyDialog = overlay != Overlay.NONE || logToView != null || converter.access != null || converter.askAgain
    val shortcut by rememberUpdatedState<(Key, Boolean, Boolean) -> Boolean> { key, ctrl, shift ->
        when {
            anyDialog -> false
            key == Key.F1 -> { overlay = Overlay.HELP; true }
            !ctrl -> false
            key == Key.O -> { if (shift) pickFolder() else pickFiles(); true }
            key == Key.M -> { if (!running) overlay = Overlay.MARKDOWN; true }
            key == Key.Enter || key == Key.NumPadEnter -> { converter.start(); true }
            key == Key.L -> { overlay = Overlay.LOGS; true }
            key == Key.Comma -> { overlay = Overlay.SETTINGS; true }
            else -> false
        }
    }
    DisposableEffect(link) {
        link.onShortcut = { k, c, s -> shortcut(k, c, s) }
        link.requestExit = { if (JobRunner.running) { if (overlay != Overlay.EXITING) overlay = Overlay.EXIT } else onExit() }
        onDispose { link.onShortcut = { _, _, _ -> false }; link.sink = null; link.requestExit = onExit }
    }
    LaunchedEffect(link, running) { link.sink = if (running) null else converter::add }

    var hover by remember { mutableStateOf(false) }
    val currentRunning by rememberUpdatedState(running)
    val target = remember {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) { hover = true }
            override fun onExited(event: DragAndDropEvent) { hover = false }
            override fun onEnded(event: DragAndDropEvent) { hover = false }
            override fun onDrop(event: DragAndDropEvent): Boolean {
                hover = false
                val files = (event.dragData() as? DragData.FilesList)?.readFiles()?.mapNotNull { runCatching { File(URI(it)) }.getOrNull() }.orEmpty()
                if (files.isEmpty() || currentRunning) return false
                converter.add(files)
                return true
            }
        }
    }

    // ================= Aufbau =================
    BoxWithConstraints(
        Modifier.fillMaxSize().dragAndDropTarget(shouldStartDragAndDrop = { !currentRunning && it.dragData() is DragData.FilesList }, target = target)
    ) {
        val wide = maxWidth >= 900.dp
        Column(Modifier.fillMaxSize()) {
            TopBar(onSettings = { overlay = Overlay.SETTINGS }, onLogs = { overlay = Overlay.LOGS }, onHelp = { overlay = Overlay.HELP }, onAbout = { overlay = Overlay.ABOUT })
            val inputs: @Composable (Modifier, Boolean) -> Unit = { m, fill ->
                InputCard(
                    m, fill, items, results, progress, converter.busy, running, onFiles = ::pickFiles, onFolder = ::pickFolder,
                    onMarkdown = { overlay = Overlay.MARKDOWN }, onRemove = converter::remove
                )
            }
            val output: @Composable ColumnScope.() -> Unit = {
                interrupted?.takeIf { !running }?.let { ResumeCard(it, onResume = { converter.start() }, onDiscard = { DebugLog.line("Interrupted job discarded"); JobJournal.clear() }) }
                SectionCard(tr("output_title"), AppIcons.FolderOut) { OutputFolder(settings, !running, ::pickOutput) { converter.chooseOutDir(null) } }
            }
            val panel: @Composable (Modifier, Boolean) -> Unit = { m, big ->
                ProgressPanel(m, big, progress, items, running, onStart = { converter.start() }, onStop = converter::stop)
            }
            val actions: @Composable (Modifier) -> Unit = { m ->
                Row(m, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton(AppIcons.Reset, tr("btn_reset"), !running, Modifier.weight(1f)) { overlay = Overlay.RESET }
                    SoftButton(AppIcons.Exit, tr("btn_exit"), true, Modifier.weight(1f)) { link.requestExit() }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (wide) Row(Modifier.fillMaxSize().padding(start = 18.dp, end = 4.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    inputs(Modifier.weight(1.25f).fillMaxHeight(), true)
                    // Die Laufleiste liegt im rechten Fensterrand, damit alle Karten gleich breit sind
                    Column(Modifier.weight(1f)) {
                        Column(Modifier.weight(1f)) {
                            ScrollColumn { Column(verticalArrangement = Arrangement.spacedBy(14.dp), content = output) }
                        }
                        Spacer(Modifier.height(14.dp))
                        panel(Modifier.padding(end = 14.dp), true)
                        actions(Modifier.padding(top = 12.dp, end = 14.dp))
                    }
                } else ScrollColumn(Modifier.fillMaxSize().padding(start = 12.dp)) {
                    Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        inputs(Modifier, false)
                        output()
                    }
                }
                SnackbarHost(snackbar, Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter).widthIn(max = 600.dp).padding(12.dp))
            }
            if (!wide) {
                panel(Modifier.padding(horizontal = 12.dp), false)
                actions(Modifier.padding(12.dp))
            }
        }
        if (hover) DropOverlay()
    }

    // ================= Dialoge =================
    val close = { overlay = Overlay.NONE }
    when (overlay) {
        Overlay.NONE -> {}
        Overlay.SETTINGS -> SettingsDialog(
            settings, running, theme, onTheme, onLanguage = { close(); onLanguage(it) }, onPickOutput = ::pickOutput,
            onUseInputFolder = { converter.chooseOutDir(null) }, onLogs = { overlay = Overlay.LOGS }, onDismiss = close
        )
        Overlay.LOGS -> LogListDialog(close, onView = { close(); logToView = it }, onSave = ::saveLog, onFolder = { DesktopIntegration.open(DebugLog.folder) })
        Overlay.HELP -> HelpDialog(close)
        Overlay.MARKDOWN -> {
            val first = remember { converter.droppedList }
            MarkdownDialog(first, pickers, onAdd = converter::addResolved) { converter.droppedList = null; close() }
        }
        Overlay.RESET -> ConfirmDialog(tr("reset_confirm_title"), tr("reset_confirm_text"), tr("btn_reset"), close, converter::reset)
        Overlay.EXIT -> ConfirmDialog(tr("exit_running_title"), tr("exit_running_text"), tr("exit_stop_and_quit"), { if (overlay == Overlay.EXIT) close() }) {
            converter.stop()
            overlay = Overlay.EXITING
        }
        Overlay.EXITING -> {
            AlertDialog(onDismissRequest = {}, confirmButton = {}, text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(tr("exit_closing"))
                }
            })
            LaunchedEffect(Unit) {
                val deadline = System.currentTimeMillis() + 15_000
                while (JobRunner.running && System.currentTimeMillis() < deadline) delay(100)
                onExit()
            }
        }
        Overlay.ABOUT -> {
            val licenses = remember { AppDirs.programDir?.let { File(it, "licenses") }?.takeIf { it.isDirectory } }
            AlertDialog(
                onDismissRequest = close, title = { AppTitle(26.sp) }, text = { Text(tr("about_text", iso(AppInfo.version))) },
                confirmButton = { DefaultButton(tr("ok"), close) },
                dismissButton = licenses?.let { { TextButton(onClick = { DesktopIntegration.open(it) }) { Text(tr("btn_licenses")) } } }
            )
        }
    }
    logToView?.let { f ->
        LogViewerDialog(f, onDismiss = { logToView = null }, onFolder = { DesktopIntegration.showInFolder(f) }, onSave = { saveLog(f) })
    }
    converter.access?.let { p ->
        AccessDialog(
            p, onChooseOutput = ::pickOutput, onUseInput = { converter.chooseOutDir(null) },
            onSkip = { converter.start(again = p.again, skipUnwritable = true) }, onDismiss = { converter.access = null }
        )
    }
    if (converter.askAgain) ConfirmDialog(null, tr("start_all_done"), tr("start_again"), { converter.askAgain = false }) { converter.start(again = true) }
}

// ================= Kopf =================

/** „DJVU → PDF“ in Serifenschrift wie auf dem Telefon, in jeder Sprache von links nach rechts. */
@Composable
internal fun AppTitle(size: TextUnit, modifier: Modifier = Modifier) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = AppInfo.TITLE }, verticalAlignment = Alignment.CenterVertically) {
        val style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = size, lineHeight = size * 1.2f)
        val color = MaterialTheme.colorScheme.onBackground
        Text("DJVU", style = style, color = color, maxLines = 1)
        Icon(AppIcons.Arrow, null, Modifier.padding(horizontal = 6.dp).size(with(LocalDensity.current) { size.toDp() }), tint = color)
        Text("PDF", style = style, color = color, maxLines = 1)
    }
}

@Composable
private fun TopBar(onSettings: () -> Unit, onLogs: () -> Unit, onHelp: () -> Unit, onAbout: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        AppTitle(32.sp)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, tr("menu_settings")) }
        Box {
            IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, tr("menu_more")) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                @Composable
                fun entry(text: String, icon: ImageVector, action: () -> Unit) =
                    DropdownMenuItem(text = { Text(text) }, leadingIcon = { Icon(icon, null) }, onClick = { open = false; action() })
                entry(tr("menu_settings"), Icons.Default.Settings, onSettings)
                HorizontalDivider()
                entry(tr("menu_logs"), AppIcons.Log, onLogs)
                entry(tr("menu_log_folder"), AppIcons.Folder) { DesktopIntegration.open(DebugLog.folder) }
                HorizontalDivider()
                entry(tr("menu_help"), Icons.AutoMirrored.Filled.List, onHelp)
                entry(tr("settings_about"), Icons.Default.Info, onAbout)
            }
        }
    }
}

@Composable
private fun DropOverlay() {
    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(c.background.copy(alpha = 0.88f)).padding(24.dp).border(3.dp, c.primary, RoundedCornerShape(20.dp)), Alignment.Center) {
        Text(tr("drop_hint"), style = MaterialTheme.typography.headlineSmall, color = c.primary, textAlign = TextAlign.Center)
    }
}

// ================= Eingabe =================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InputCard(
    modifier: Modifier, fill: Boolean, items: List<InputItem>, results: Map<String, ItemResult>, progress: Progress, busy: Boolean, running: Boolean,
    onFiles: () -> Unit, onFolder: () -> Unit, onMarkdown: () -> Unit, onRemove: (InputItem) -> Unit
) = SectionCard(tr("input_title"), AppIcons.Files, modifier) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        PickButton(AppIcons.Document, tr("input_files"), !running, onFiles)
        PickButton(AppIcons.Folder, tr("input_folder"), !running, onFolder)
        PickButton(AppIcons.Markdown, tr("input_markdown"), !running, onMarkdown)
    }
    Hint(tr("input_hint"), Modifier.padding(top = 4.dp))
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
    Spacer(Modifier.height(8.dp))
    if (items.isEmpty()) {
        Column(
            (if (fill) Modifier.weight(1f) else Modifier.height(150.dp)).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(AppIcons.Document, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.outlineVariant)
            Text(tr("input_empty"), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Text(tr("input_drop"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    } else {
        Text(
            tr("input_summary", items.size, formatSize(items.sumOf { it.size.coerceAtLeast(0) })),
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(4.dp))
        val state = rememberLazyListState()
        // Während des Auftrags bleibt die bearbeitete Datei im Blick
        val first = progress.active.keys.firstOrNull()
        val active = remember(first, items) { if (first == null) -1 else items.indexOfFirst { it.id == first } }
        LaunchedEffect(active) {
            if (active >= 0 && state.layoutInfo.visibleItemsInfo.none { it.index == active && it.offset >= 0 && it.offset + it.size <= state.layoutInfo.viewportEndOffset })
                state.animateScrollToItem((active - 1).coerceAtLeast(0))
        }
        ScrollList(if (fill) Modifier.weight(1f, fill = false) else Modifier.heightIn(max = 340.dp), state) {
            items(items, key = { it.id }) { ItemRow(it, results[it.id], progress.active[it.id], running, onRemove) }
        }
    }
}

@Composable
private fun PickButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) =
    FilledTonalButton(onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) { ButtonContent(icon, label) }

@Composable
private fun ItemRow(item: InputItem, result: ItemResult?, active: FileProgress?, running: Boolean, onRemove: (InputItem) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
            Icon(AppIcons.Document, null, Modifier.padding(top = 3.dp).size(22.dp), tint = scheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(iso(item.name), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                    if (result != null) { Spacer(Modifier.width(10.dp)); StatusChip(result.status) }
                }
                Hint(listOfNotNull(iso(item.folder), formatSize(item.size).takeIf { item.size >= 0 }).joinToString(" · "), maxLines = 1)
                if (active != null) {
                    LinearProgressIndicator(progress = { active.fraction }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(5.dp), drawStopIndicator = {})
                    Hint(if (active.pages > 0) pageOf(active) else " ", maxLines = 1)
                }
                if (result?.status == ItemStatus.DONE && result.output != null) {
                    Text(
                        tr("result_line", result.pages, formatSize(result.bytes)) + " · " + iso(result.output.name),
                        style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    if (result.output.parent != item.folder) Hint(iso(result.output.parent.orEmpty()), maxLines = 1)
                    if (result.damaged.isNotEmpty()) Warning(tr("damaged_pages", result.damaged.size, result.pages, iso(Processor.ranges(result.damaged))))
                    if (result.missing.isNotEmpty()) Warning(Processor.missingText(result.missing))
                    Row {
                        val pad = PaddingValues(horizontal = 8.dp)
                        TextButton(onClick = { DesktopIntegration.open(result.output) }, contentPadding = pad) { Text(tr("result_open")) }
                        TextButton(onClick = { DesktopIntegration.showInFolder(result.output) }, contentPadding = pad) { Text(tr("show_in_folder")) }
                    }
                }
                if (result?.status == ItemStatus.FAILED && result.message != null)
                    Text(result.message, style = MaterialTheme.typography.bodySmall, color = scheme.error)
            }
            IconButton(onClick = { onRemove(item) }, enabled = !running) { Icon(Icons.Default.Close, tr("input_remove")) }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
    }
}

@Composable
private fun Warning(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary, maxLines = 4, overflow = TextOverflow.Ellipsis)

/** „Seite 12 von 300“ */
private fun pageOf(p: FileProgress) = tr("page_of", p.page, p.pages).replaceFirstChar { it.titlecase(AppLanguage.locale) }

@Composable
private fun StatusChip(status: ItemStatus) {
    val scheme = MaterialTheme.colorScheme
    val (label, color) = when (status) {
        ItemStatus.PENDING -> "status_pending" to scheme.onSurfaceVariant
        ItemStatus.CONVERTING -> "status_converting" to scheme.secondary
        ItemStatus.DONE -> "status_done" to scheme.primary
        ItemStatus.FAILED -> "status_failed" to scheme.error
        ItemStatus.CANCELLED -> "status_cancelled" to scheme.tertiary
    }
    Box(Modifier.border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text(tr(label), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

// ================= Unterbrochener Auftrag =================

@Composable
private fun ResumeCard(info: JobJournal.Interrupted, onResume: () -> Unit, onDiscard: () -> Unit) = Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
    modifier = Modifier.fillMaxWidth()
) {
    Column(Modifier.padding(16.dp)) {
        Text(tr("resume_title"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(tr("resume_text", info.done, info.total), Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onResume) { Text(tr("resume_continue")) }
            OutlinedButton(onClick = onDiscard) { Text(tr("resume_discard")) }
        }
    }
}

// ================= Fortschritt =================

/** Dunkles Feld wie auf dem Telefon: Prozent, Balken, vergangene Zeit und Restzeit, aktuelle Datei, Start und Stopp. */
@Composable
private fun ProgressPanel(modifier: Modifier, big: Boolean, p: Progress, items: List<InputItem>, running: Boolean, onStart: () -> Unit, onStop: () -> Unit) = Surface(
    modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Ink, contentColor = Paper,
    border = if (MaterialTheme.colorScheme.background == Paper) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(p.running) { while (p.running) { now = System.currentTimeMillis(); delay(500) } }
    val elapsed = if (p.running && p.startedAt > 0) now - p.startedAt else p.elapsedMs
    Column(Modifier.padding(horizontal = 18.dp, vertical = if (big) 16.dp else 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("progress_title"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(tr("percent", (p.fraction * 100).toInt()), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Amber)
        }
        LinearProgressIndicator(
            progress = { p.fraction }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(10.dp),
            color = Amber, trackColor = Color(0xFF47716D), drawStopIndicator = {}
        )
        val rest = when {
            !p.running -> null
            p.remainingMs == null -> tr("progress_remaining_unknown")
            else -> tr("progress_remaining", formatDuration((p.remainingMs - (now - p.emittedAt).coerceAtLeast(0)).coerceAtLeast(0)))
        }
        Text(
            listOfNotNull(tr("progress_elapsed", formatDuration(elapsed)), rest).joinToString("   ·   "),
            style = MaterialTheme.typography.bodySmall, color = Color(0xFFE2E9DF)
        )
        val finished = p.okCount + p.failCount
        val current = p.active.entries.singleOrNull()
        val name = current?.let { c -> items.firstOrNull { it.id == c.key }?.name }
        Text(
            when {
                p.phase == Phase.IDLE -> tr("progress_ready")
                p.phase == Phase.DONE -> tr("progress_done", p.okCount, p.failCount, formatDuration(p.elapsedMs))
                p.phase == Phase.CANCELLED -> tr("progress_cancelled")
                name != null -> tr("progress_file", (finished + 1).coerceAtMost(p.fileCount), p.fileCount, iso(name))
                else -> tr("progress_parallel", finished, p.fileCount, p.active.size)
            },
            Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis
        )
        if (big) Text(current?.value?.takeIf { it.pages > 0 }?.let(::pageOf) ?: " ", style = MaterialTheme.typography.bodySmall, color = Color(0xFFE2E9DF), maxLines = 1)
        Button(
            onClick = if (running) onStop else onStart, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(if (big) 50.dp else 44.dp), shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Ink)
        ) { if (running) ButtonContent(Icons.Default.Close, tr("btn_stop")) else ButtonContent(AppIcons.Convert, tr("btn_start")) }
    }
}

@Composable
private fun SoftButton(icon: ImageVector, label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) =
    FilledTonalButton(onClick, modifier.height(44.dp), enabled = enabled, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { ButtonContent(icon, label) }
