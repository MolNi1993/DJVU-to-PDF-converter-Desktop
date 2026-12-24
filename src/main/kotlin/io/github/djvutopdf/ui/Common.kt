package io.github.djvutopdf.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.djvutopdf.AppLanguage
import io.github.djvutopdf.Txt
import java.text.NumberFormat
import java.util.Locale

/** Übersetzter Text in der Oberflächensprache. */
internal fun tr(id: String, vararg args: Any?): String = Txt.get(id, *args)

/** Pfade und Dateinamen als eigene Leserichtung einbetten – nötig in Arabisch/Urdu. */
internal fun iso(s: String) = Txt.iso(s)

/** 75_000 → „01:15“, 3_725_000 → „1:02:05“. Ziffern bewusst lateinisch. */
fun formatDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return Txt.num(if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec) else String.format(Locale.ROOT, "%02d:%02d", m, sec))
}

fun formatSize(bytes: Long): String {
    if (bytes < 0) return "?"
    val nf = NumberFormat.getNumberInstance(AppLanguage.locale).apply { maximumFractionDigits = 1; minimumFractionDigits = 0 }
    return Txt.num(when {
        bytes >= 1L shl 30 -> nf.format(bytes / (1024.0 * 1024 * 1024)) + " GB"
        bytes >= 1L shl 20 -> nf.format(bytes / (1024.0 * 1024)) + " MB"
        bytes >= 1L shl 10 -> nf.format(bytes / 1024.0) + " KB"
        else -> "$bytes B"
    })
}

/** Nebentext in gedämpfter Farbe. */
@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) = Text(
    text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = maxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
)

@Composable
internal fun RowScope.ButtonContent(icon: ImageVector, text: String) {
    Icon(icon, null, Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
    Text(text, maxLines = 1)
}

/** Beschriftung mit Schalter; die ganze Zeile ist anklickbar. */
@Composable
internal fun SwitchRow(title: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = null, enabled = enabled,
            // Auch während eines Laufs soll „an“ als „an“ erkennbar bleiben
            colors = SwitchDefaults.colors(disabledCheckedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f))
        )
    }
}

@Composable
internal fun RadioRow(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 34.dp).clip(RoundedCornerShape(8.dp))
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick).padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Karte mit Überschrift und Symbol. */
@Composable
internal fun SectionCard(title: String, icon: ImageVector? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** Liste mit Bildlaufleiste. */
@Composable
internal fun ScrollList(
    modifier: Modifier, state: LazyListState = rememberLazyListState(), padding: PaddingValues = PaddingValues(0.dp), content: LazyListScope.() -> Unit
) {
    Box(modifier) {
        LazyColumn(Modifier.fillMaxWidth().padding(end = 12.dp), state = state, contentPadding = padding, content = content)
        // Die Leiste richtet sich nach der Liste, nicht umgekehrt: Kurze Listen bleiben kurz
        Box(Modifier.matchParentSize()) { VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight()) }
    }
}

/** Spalte mit Bildlaufleiste, so hoch wie ihr Inhalt, höchstens so hoch wie der Platz. */
@Composable
internal fun ScrollColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Box(modifier) {
        Column(Modifier.verticalScroll(scroll).padding(end = 14.dp), content = content)
        VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.matchParentSize().wrapContentWidth(Alignment.End))
    }
}

/** Größeres Fenster im Fenster mit Titel und „Schließen“. */
@Composable
internal fun BigDialog(
    title: String, onDismiss: () -> Unit, maxWidth: Dp = 640.dp, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit
) = Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.padding(16.dp).widthIn(max = maxWidth).fillMaxWidth()
    ) {
        Column(Modifier.padding(start = 24.dp, end = 14.dp, top = 20.dp, bottom = 12.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            Column(Modifier.weight(1f, fill = false), content = content)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                actions()
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(tr("close")) }
            }
        }
    }
}
