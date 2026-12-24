package io.github.djvutopdf.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.defaultScrollbarStyle
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.djvutopdf.AppLanguage
import io.github.djvutopdf.DesktopIntegration
import io.github.djvutopdf.ThemeMode

// Farben der Android-App: Papier, Tinte, Petrol und Bernstein
internal val Paper = Color(0xFFF5F3EB)
internal val Ink = Color(0xFF153C3A)
internal val Amber = Color(0xFFF5BD79)

private val Light = lightColorScheme(
    primary = Color(0xFF12645F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5EEEA),
    onPrimaryContainer = Ink,
    secondary = Color(0xFF12645F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5EEEA),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF8A5A00),
    tertiaryContainer = Color(0xFFFBE6CB),
    onTertiaryContainer = Color(0xFF3B2500),
    error = Color(0xFF983D25),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE4E6DC),
    onSurfaceVariant = Color(0xFF526562),
    outline = Color(0xFF82928E),
    outlineVariant = Color(0xFFCDD4CC),
    surfaceContainerLowest = Color(0xFFFFFEFA),
    surfaceContainerLow = Color(0xFFFFFEFA),
    surfaceContainer = Color(0xFFFAF9F2),
    surfaceContainerHigh = Color(0xFFFFFEFA),
    surfaceContainerHighest = Color(0xFFE8EAE0),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF86CFC7),
    onPrimary = Color(0xFF003733),
    primaryContainer = Color(0xFF21423F),
    onPrimaryContainer = Color(0xFFD5ECE7),
    secondary = Color(0xFF86CFC7),
    onSecondary = Color(0xFF003733),
    secondaryContainer = Color(0xFF21423F),
    onSecondaryContainer = Color(0xFFD5ECE7),
    tertiary = Amber,
    tertiaryContainer = Color(0xFF52380F),
    onTertiaryContainer = Color(0xFFFFE0B8),
    error = Color(0xFFFFB4A0),
    background = Color(0xFF0F1817),
    onBackground = Color(0xFFE1E6E1),
    surface = Color(0xFF0F1817),
    onSurface = Color(0xFFE1E6E1),
    onSurfaceVariant = Color(0xFFB2C1BC),
    outline = Color(0xFF7C8B87),
    outlineVariant = Color(0xFF374643),
    surfaceContainerLowest = Color(0xFF0A1211),
    surfaceContainerLow = Color(0xFF172322),
    surfaceContainer = Color(0xFF1B2827),
    surfaceContainerHigh = Color(0xFF1F2D2B),
    surfaceContainerHighest = Color(0xFF2A3937),
)

/** Linux meldet das Farbschema nicht über Compose; einmal beim Start abgefragt. */
private val linuxDark: Boolean? by lazy { DesktopIntegration.linuxPrefersDark() }

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> linuxDark ?: isSystemInDarkTheme()
}

/** Farben, Leserichtung und Schriftwahl passend zur Sprache (z. B. chinesische statt japanischer Zeichenformen). */
@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) Dark else Light
    val lang = AppLanguage.code
    val typography = remember(lang) { Typography().withLocale(LocaleList(AppLanguage.localeOf(lang).toLanguageTag())) }
    MaterialTheme(colorScheme = scheme, typography = typography) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (AppLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalContentColor provides scheme.onBackground,
            // Mausbedienung: etwas dichter als auf dem Telefon
            LocalMinimumInteractiveComponentSize provides 32.dp,
            LocalScrollbarStyle provides defaultScrollbarStyle().copy(
                unhoverColor = scheme.onSurface.copy(alpha = 0.18f), hoverColor = scheme.onSurface.copy(alpha = 0.45f)
            ),
            content = content
        )
    }
}

private fun Typography.withLocale(l: LocaleList): Typography {
    fun TextStyle.x() = copy(localeList = l)
    return copy(
        displayLarge.x(), displayMedium.x(), displaySmall.x(), headlineLarge.x(), headlineMedium.x(), headlineSmall.x(),
        titleLarge.x(), titleMedium.x(), titleSmall.x(), bodyLarge.x(), bodyMedium.x(), bodySmall.x(),
        labelLarge.x(), labelMedium.x(), labelSmall.x()
    )
}
