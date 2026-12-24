package com.smishguard.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val Blue: Color @Composable get() = MaterialTheme.colorScheme.primary
val BlueDark: Color @Composable get() = MaterialTheme.colorScheme.tertiary
val BlueSoft: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
val ChatBg: Color @Composable get() = MaterialTheme.colorScheme.background
val Ink: Color @Composable get() = MaterialTheme.colorScheme.onSurface
val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Line: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
val BubbleBorder: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
val DangerBg: Color @Composable get() = MaterialTheme.colorScheme.errorContainer
val DangerFg: Color @Composable get() = MaterialTheme.colorScheme.onErrorContainer
val WarnBg: Color @Composable get() = MaterialTheme.colorScheme.tertiaryContainer
val WarnFg: Color @Composable get() = MaterialTheme.colorScheme.onTertiaryContainer
val LowRiskBg: Color @Composable get() = MaterialTheme.colorScheme.secondaryContainer
val LowRiskFg: Color @Composable get() = MaterialTheme.colorScheme.onSecondaryContainer
val Panel: Color @Composable get() = MaterialTheme.colorScheme.surface
val OnBlue: Color @Composable get() = MaterialTheme.colorScheme.onPrimary

private val Light = lightColorScheme(
    secondaryContainer = Color(0xFFDFF8F1),
    onSecondaryContainer = Color(0xFF096853),
    primary = Color(0xFF3455CC),
    tertiary = Color(0xFF16365E),
    primaryContainer = Color(0xFFEAF0FF),
    background = Color(0xFFF3F6FB),
    onSurface = Color(0xFF12233F),
    onSurfaceVariant = Color(0xFF566781),
    outlineVariant = Color(0xFFE3EBF8),
    outline = Color(0xFF8293AA),
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFFB42318),
    tertiaryContainer = Color(0xFFFFF4E0),
    onTertiaryContainer = Color(0xFFB54708),
    surface = Color(0xFFFFFFFF),
    onPrimary = Color(0xFFFFFFFF),
    surfaceTint = Color.Transparent,
)

private val Dark = darkColorScheme(
    secondaryContainer = Color(0xFF123D37),
    onSecondaryContainer = Color(0xFF83E8CD),
    primary = Color(0xFFA6BEFF),
    tertiary = Color(0xFFC4D4FF),
    primaryContainer = Color(0xFF243962),
    background = Color(0xFF0D1422),
    onSurface = Color(0xFFEAF0FF),
    onSurfaceVariant = Color(0xFFB2C1DA),
    outlineVariant = Color(0xFF2B3950),
    outline = Color(0xFF71839C),
    errorContainer = Color(0xFF50222E),
    onErrorContainer = Color(0xFFFFB4BA),
    tertiaryContainer = Color(0xFF49331D),
    onTertiaryContainer = Color(0xFFFFCA80),
    surface = Color(0xFF172236),
    onPrimary = Color(0xFF0C224F),
    surfaceTint = Color.Transparent,
)

@Composable
fun SmishGuardTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) Dark else Light
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        window.statusBarColor = scheme.background.toArgb()
        window.navigationBarColor = scheme.surface.toArgb()
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
