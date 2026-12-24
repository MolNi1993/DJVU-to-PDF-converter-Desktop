package io.github.djvutopdf.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.djvutopdf.AccessProblem
import io.github.djvutopdf.AppLanguage
import io.github.djvutopdf.AppSettings
import io.github.djvutopdf.DebugLog
import io.github.djvutopdf.FileFinder
import io.github.djvutopdf.InputItem
import io.github.djvutopdf.LogPolicy
import io.github.djvutopdf.Prefs
import io.github.djvutopdf.SettingsStore
import io.github.djvutopdf.ThemeMode
import io.github.djvutopdf.brief
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Bestätigungsknopf, der sofort den Fokus hat: Die Eingabetaste schließt den Hinweis. */
@Composable
internal fun DefaultButton(text: String, onClick: () -> Unit) {
    val focus = remember { FocusRequester() }
    TextButton(onClick = onClick, modifier = Modifier.focusRequester(focus)) { Text(text) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** Rückfrage mit zwei Knöpfen. */
@Composable
internal fun ConfirmDialog(title: String?, text: String, yes: String, onDismiss: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss, title = title?.let { { Text(it) } }, text = { Text(text) },
    confirmButton = { DefaultButton(yes) { onDismiss(); onYes() } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(tr("cancel")) } }
)

// ================= Einstellungen =================

/** Einstellungen: Sprache (Liste eingeklappt), Farbschema, Dateien und Ordner, Tempo, Debug-Protokoll. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsDialog(
    settings: AppSettings, running: Boolean, theme: ThemeMode, onTheme: (ThemeMode) -> Unit, onLanguage: (String) -> Unit,
    onPickOutput: () -> Unit, onUseInputFolder: () -> Unit, onLogs: () -> Unit, onDismiss: () -> Unit
) = BigDialog(tr("menu_settings"), onDismiss) {
    var open by remember { mutableStateOf(false) }
    ScrollColumn {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { open = !open }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(tr("settings_language"), style = MaterialTheme.typography.titleMedium)
                Text(iso(AppLanguage.nativeNames.getValue(AppLanguage.code)), style = MaterialTheme.typography.bodyLarge)
                Hint(tr("settings_language_hint"))
            }
            Icon(Icons.Default.KeyboardArrowDown, null, Modifier.rotate(if (open) 180f else 0f))
        }
        AnimatedVisibility(open) { Column { LanguageOptions(onLanguage) } }
        Divider()

        Text(tr("theme_title"), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(ThemeMode.SYSTEM to "theme_system", ThemeMode.LIGHT to "theme_light", ThemeMode.DARK to "theme_dark").forEach { (m, label) ->
                FilterChip(selected = theme == m, onClick = { onTheme(m) }, label = { Text(tr(label)) })
            }
        }
        Divider()

        Text(tr("settings_files"), style = MaterialTheme.typography.titleMedium)
        SwitchRow(tr("settings_subfolders"), settings.includeSubfolders) { v -> SettingsStore.update { it.copy(includeSubfolders = v) } }
        Spacer(Modifier.height(4.dp))
        OutputFolder(settings, !running, onPickOutput, onUseInputFolder)
        Divider()

        Text(tr("settings_parallel"), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppSettings.PARALLEL_CHOICES.forEach { n ->
                FilterChip(
                    selected = settings.parallel == n, enabled = !running, onClick = { SettingsStore.update { it.copy(parallel = n) } },
                    label = { Text(if (n == 0) tr("settings_parallel_auto", AppSettings.autoParallel) else "$n") }
                )
            }
        }
        Divider()

        LogSettings(onLogs)
    }
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(vertical = 12.dp))

/** Anzeige und Auswahl des Ausgabeordners. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OutputFolder(settings: AppSettings, enabled: Boolean, onChoose: () -> Unit, onUseInput: () -> Unit) {
    Text(tr("output_folder"), style = MaterialTheme.typography.labelLarge)
    Text(
        settings.outDir?.let { iso(it.path) } ?: tr("output_same_as_input"),
        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis
    )
    Spacer(Modifier.height(4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onChoose, enabled = enabled) { Text(tr("output_choose")) }
        if (settings.outDir != null) TextButton(onClick = onUseInput, enabled = enabled) { Text(tr("output_use_input")) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogSettings(onLogs: () -> Unit) {
    var manual by remember { mutableStateOf(DebugLog.manual) }
    var permanent by remember { mutableStateOf(Prefs.logPermanent) }
    var minutes by remember { mutableStateOf(Prefs.logMinutes.toString()) }
    var status by remember { mutableStateOf(logStatus()) }
    LaunchedEffect(manual, permanent, minutes) { while (true) { status = logStatus(); delay(1_000) } }

    Text(tr("settings_log"), style = MaterialTheme.typography.titleMedium)
    Text(tr("settings_log_status", status), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { DebugLog.activate(true); manual = true }, enabled = !manual) { Text(tr("settings_log_now")) }
        OutlinedButton(onClick = onLogs) { ButtonContent(AppIcons.Log, tr("menu_logs")) }
    }
    SwitchRow(tr("settings_log_permanent"), permanent) {
        permanent = it
        Prefs.logPermanent = it
        DebugLog.line("Permanent logging: $it")
    }
    OutlinedTextField(
        value = minutes, enabled = !permanent, singleLine = true, isError = minutes.isEmpty(), label = { Text(tr("settings_log_minutes")) },
        onValueChange = { t ->
            minutes = t.filter { it in '0'..'9' }.take(6)
            minutes.toIntOrNull()?.takeIf { it != Prefs.logMinutes }?.let {
                Prefs.logMinutes = it
                DebugLog.line("Logging minutes after start: ${Prefs.logMinutes}")
            }
        },
        supportingText = if (minutes.isEmpty()) { { Text(tr("settings_log_minutes_invalid", Prefs.logMinutes)) } } else null,
        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && minutes.isEmpty()) minutes = Prefs.logMinutes.toString() }
    )
    Spacer(Modifier.height(4.dp))
    Hint(tr("settings_log_info"))
}

private fun logStatus(): String {
    val st = DebugLog.status()
    fun until() = iso(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, AppLanguage.locale).format(Date(st.until)))
    return when (st.reason) {
        LogPolicy.Reason.PERMANENT -> tr("log_state_permanent")
        LogPolicy.Reason.MANUAL -> tr("log_state_manual")
        LogPolicy.Reason.FIRST_INSTALL -> tr("log_state_install", until())
        LogPolicy.Reason.AFTER_START -> tr("log_state_window", until())
        null -> tr("log_state_off")
    }
}

/** Die 11 Sprachen, jede mit ihrem eigenen Namen. */
@Composable
internal fun LanguageOptions(onPick: (String) -> Unit) = AppLanguage.ordered.forEach { code ->
    RadioRow(iso(AppLanguage.nativeNames.getValue(code)), code == AppLanguage.code) { if (code != AppLanguage.code) onPick(code) }
}

// ================= Sprachwahl beim ersten Start =================

@Composable
fun LanguageScreen(onPick: (String) -> Unit, onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 560.dp).padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppTitle(30.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text(tr("lang_pick_title"), style = MaterialTheme.typography.titleLarge)
        Hint(tr("lang_pick_text"))
        Spacer(Modifier.height(12.dp))
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
            ScrollColumn(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) { LanguageOptions(onPick) }
        }
        Spacer(Modifier.height(14.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(tr("lang_pick_continue")) }
    }
}

// ================= Hilfe und Info =================

@Composable
internal fun HelpDialog(onDismiss: () -> Unit) = BigDialog(tr("menu_help"), onDismiss, maxWidth = 720.dp) {
    ScrollColumn {
        listOf("help_h1" to "help_t1", "help_h2" to "help_t2", "help_h3" to "help_t3", "help_h4" to "help_t4", "help_h5" to "help_t5").forEach { (title, text) ->
            Text(tr(title), style = MaterialTheme.typography.titleMedium)
            Text(tr(text), Modifier.padding(top = 2.dp, bottom = 14.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Text(tr("help_h6"), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        val ctrl = tr("key_ctrl")
        listOf(
            "$ctrl+O" to tr("input_files"),
            "$ctrl+${tr("key_shift")}+O" to tr("input_folder"),
            "$ctrl+M" to tr("input_markdown"),
            "$ctrl+${tr("key_enter")}" to tr("btn_start"),
            "$ctrl+L" to tr("menu_logs"),
            "$ctrl+," to tr("menu_settings"),
            "F1" to tr("menu_help"),
        ).forEach { (keys, what) ->
            Row(Modifier.padding(vertical = 2.dp)) {
                Text(iso(keys), Modifier.width(170.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(what, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// ================= Kein Schreibzugriff =================

@Composable
internal fun AccessDialog(p: AccessProblem, onChooseOutput: () -> Unit, onUseInput: () -> Unit, onSkip: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Default.Warning, null) },
    title = { Text(tr("access_title")) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                if (p.chosenFolder) tr("access_output", iso(p.folders.first().path))
                else tr("access_text", p.items.size, p.folders.take(4).joinToString(", ") { iso(it.path) } + if (p.folders.size > 4) " …" else "")
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onChooseOutput, modifier = Modifier.fillMaxWidth()) { Text(tr("access_choose_output")) }
            if (p.chosenFolder) OutlinedButton(onClick = onUseInput, modifier = Modifier.fillMaxWidth()) { Text(tr("output_use_input")) }
            else TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text(tr("access_skip")) }
        }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClick = onDismiss) { Text(tr("cancel")) } }
)

// ================= Markdown-Liste =================

/** @param first Liste, die sofort geladen wird (ins Fenster gezogene Datei) */
@Composable
internal fun MarkdownDialog(first: File?, pickers: Pickers, onAdd: (List<InputItem>) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var base by remember { mutableStateOf<File?>(null) }
    var result by remember { mutableStateOf<FileFinder.MarkdownResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun load(f: File) = scope.launch {
        withContext(Dispatchers.IO) { runCatching { require(f.length() < 20_000_000) { "file too large" }; f.readText().removePrefix("\uFEFF") } }.fold({
            text = it
            base = f.absoluteFile.parentFile // Pfade in einer Liste gelten fast immer ab ihrem eigenen Ordner
            error = null
            DebugLog.line("Markdown file loaded: ${f.path} (${it.length} characters)")
        }) { error = tr("err_generic", iso(it.brief())) }
    }
    fun pick(block: suspend () -> Unit) { if (!working) { working = true; scope.launch { try { block() } finally { working = false } } } }
    LaunchedEffect(first) { first?.let { load(it) } }

    val r = result
    if (r != null) {
        AlertDialog(
            onDismissRequest = onDismiss, title = { Text(tr("md_title")) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(tr("md_result", r.found.size, r.missing.size))
                    if (r.missing.isNotEmpty()) {
                        Text(tr("md_not_found"), Modifier.padding(top = 8.dp), fontWeight = FontWeight.SemiBold)
                        SelectionContainer {
                            Text(r.missing.take(200).joinToString("\n") { "• " + iso(it) } + if (r.missing.size > 200) "\n…" else "", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = { DefaultButton(tr("ok"), onDismiss) }
        )
        return
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(tr("md_title")) },
        text = {
            Column(Modifier.widthIn(min = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("md_hint"), style = MaterialTheme.typography.bodySmall)
                // Pfade stehen auch in Arabisch und Urdu links
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().height(200.dp).focusRequester(focus),
                        placeholder = { Text("- Book.djvu\n- [Title](Scans/Volume%202.djvu)", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)) }
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                OutlinedButton(onClick = { pick { pickers.markdown()?.let { load(it) } } }, modifier = Modifier.fillMaxWidth()) { Text(tr("md_load_file")) }
                OutlinedButton(onClick = { pick { pickers.folder(tr("md_base_none"), base)?.let { base = it } } }, modifier = Modifier.fillMaxWidth()) {
                    Text(base?.let { tr("md_base", iso(it.path)) } ?: tr("md_base_none"), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (working) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = !working && text.isNotBlank(), onClick = {
                working = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) { FileFinder.resolveMarkdown(text, base) }
                    working = false
                    if (res.found.isNotEmpty()) onAdd(res.found)
                    if (res.found.isNotEmpty() && res.missing.isEmpty()) onDismiss() else result = res
                }
            }) { Text(tr("md_add")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("cancel")) } }
    )
}

// ================= Protokolle =================

/** Liste der Debug-Protokolle: ansehen, speichern, löschen. */
@Composable
internal fun LogListDialog(onDismiss: () -> Unit, onView: (File) -> Unit, onSave: (File) -> Unit, onFolder: () -> Unit) {
    var refresh by remember { mutableIntStateOf(0) }
    val files = remember(refresh) { DebugLog.listLogs() }
    var confirm by remember { mutableStateOf(false) }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM, AppLanguage.locale) }
    BigDialog(tr("logs_title"), onDismiss, maxWidth = 720.dp, actions = {
        TextButton(enabled = files.isNotEmpty(), onClick = { confirm = true }) { Text(tr("logs_delete_all")) }
        TextButton(onClick = onFolder) { Text(tr("menu_log_folder")) }
    }) {
        if (files.isEmpty()) Text(tr("logs_empty"), style = MaterialTheme.typography.bodyMedium)
        else ScrollList(Modifier.heightIn(max = 480.dp)) {
            items(files, key = { it.name }) { f ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onView(f) }.padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(iso(fmt.format(Date(f.lastModified()))), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Hint(iso(f.name) + " · " + formatSize(f.length()) + if (f == DebugLog.currentFile()) " · " + tr("logs_current") else "")
                    }
                    TextButton(onClick = { onSave(f) }) { Text(tr("logs_export")) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
    if (confirm) ConfirmDialog(null, tr("logs_delete_confirm"), tr("delete"), { confirm = false }) { DebugLog.deleteAllExceptCurrent(); refresh++ }
}

@Composable
internal fun LogViewerDialog(file: File, onDismiss: () -> Unit, onFolder: () -> Unit, onSave: () -> Unit) {
    var text by remember(file) { mutableStateOf("") }
    var cut by remember(file) { mutableStateOf(false) }
    LaunchedEffect(file) {
        text = withContext(Dispatchers.IO) {
            runCatching {
                val len = file.length()
                val max = 400_000L
                if (len <= max) file.readText()
                else { cut = true; file.inputStream().use { it.skip(len - max); it.readBytes().decodeToString() }.substringAfter('\n') }
            }.getOrElse { tr("err_generic", iso(it.brief())) }
        }
    }
    val scroll = rememberScrollState()
    BigDialog(iso(file.name), onDismiss, maxWidth = 1100.dp, actions = {
        TextButton(onClick = onFolder) { Text(tr("show_in_folder")) }
        TextButton(onClick = onSave) { Text(tr("logs_export")) }
    }) {
        if (cut) Text(tr("logs_truncated"), color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall)
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
            // Protokolle sind englisch und stehen auch in Arabisch und Urdu links
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box {
                    SelectionContainer {
                        Text(
                            text, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp,
                            modifier = Modifier.fillMaxWidth().verticalScroll(scroll).padding(10.dp)
                        )
                    }
                    Box(Modifier.matchParentSize()) { VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight()) }
                }
            }
        }
    }
}
