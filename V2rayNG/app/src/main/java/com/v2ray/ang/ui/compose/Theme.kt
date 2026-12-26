package com.v2ray.ang.ui.compose

import android.app.Activity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private val LightColor = lightColorScheme(
    primary = Color(0xFF008F7D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC9F2EA),
    onPrimaryContainer = Color(0xFF03211C),
    secondary = Color(0xFF00A896),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6F4EE),
    onSecondaryContainer = Color(0xFF03211C),
    tertiary = Color(0xFF009966),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFA0F2D0),
    onTertiaryContainer = Color(0xFF00201A),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onError = Color(0xFFFFFFFF),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7FAF9),
    onBackground = Color(0xFF101613),
    surface = Color(0xFFF7FAF9),
    onSurface = Color(0xFF101613),
    surfaceVariant = Color(0xFFDFEAE6),
    onSurfaceVariant = Color(0xFF4A5A54),
    outline = Color(0xFF7A8B84),
    outlineVariant = Color(0xFFC4D4CE),
    inverseSurface = Color(0xFF1A2421),
    inverseOnSurface = Color(0xFFF4FFFC),
    inversePrimary = Color(0xFF00E0C7),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFF008F7D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F5F3),
    surfaceContainer = Color(0xFFE8F0ED),
    surfaceContainerHigh = Color(0xFFDFEAE6),
    surfaceContainerHighest = Color(0xFFD3E0DA),
)

private val DarkColor = darkColorScheme(
    primary = Color(0xFF00E0C7),
    onPrimary = Color(0xFF03211C),
    primaryContainer = Color(0xFF0B3D36),
    onPrimaryContainer = Color(0xFFC9F2EA),
    secondary = Color(0xFF00A896),
    onSecondary = Color(0xFF03211C),
    secondaryContainer = Color(0xFF0A2E2A),
    onSecondaryContainer = Color(0xFFD6F4EE),
    tertiary = Color(0xFF83D6B5),
    onTertiary = Color(0xFF00382E),
    tertiaryContainer = Color(0xFF005143),
    onTertiaryContainer = Color(0xFFA0F2D0),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onError = Color(0xFF690005),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF050807),
    onBackground = Color(0xFFF4FFFC),
    surface = Color(0xFF050807),
    onSurface = Color(0xFFF4FFFC),
    surfaceVariant = Color(0xFF16211D),
    onSurfaceVariant = Color(0xFF9FB3AC),
    outline = Color(0xFF5A6E66),
    outlineVariant = Color(0xFF1E2B27),
    inverseSurface = Color(0xFFF4FFFC),
    inverseOnSurface = Color(0xFF101613),
    inversePrimary = Color(0xFF008F7D),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFF00E0C7),
    surfaceContainerLowest = Color(0xFF030504),
    surfaceContainerLow = Color(0xFF0A100E),
    surfaceContainer = Color(0xFF0E1513),
    surfaceContainerHigh = Color(0xFF141D1A),
    surfaceContainerHighest = Color(0xFF1A2421),
)

private val XShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val XTypography = Typography(
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.5.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.5.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
)

// Semantic Colors
val colorPing = Color(0xFF00C9A7)
val colorPingRed = Color(0xFFFF5C7A)
val colorConfigType = Color(0xFF00A896)
val colorFabActive = Color(0xFF00E0C7)
val colorFabInactiveLight = Color(0xFFD8E2DE)
val colorFabInactiveDark = Color(0xFF1A2421)
val dividerColorLight = Color(0x1A101613)
val dividerColorDark = Color(0x14FFFFFF)

// Toast Colors 85%
val toastNormalBgLight = Color(0xD9353A3E) // Dark Gray
val toastNormalBgDark = Color(0xD94A4F54) // Darker Gray
val toastSuccessBg = Color(0xD9388E3C) // Green
val toastErrorBg = Color(0xD9D50000) // Red
val toastInfoBg = Color(0xD93F51B5) // Indigo Blue
val toastIconCircleBg = Color(0x33FFFFFF) // Semi-transparent White
val toastTextColor = Color.White // White

object ThemeManager {
    private val _themeMode = MutableStateFlow(
        MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "2") ?: "2"
    )
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(
        MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    )
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    fun setThemeMode(mode: String) {
        MmkvManager.encodeSettings(AppConfig.PREF_UI_MODE_NIGHT, mode)
        _themeMode.value = mode
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_DYNAMIC_COLOR, enabled)
        _dynamicColorEnabled.value = enabled
    }

    fun refresh() {
        _themeMode.value =
            MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "2") ?: "2"
        _dynamicColorEnabled.value =
            MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    }
}

@Composable
fun resolveDarkTheme(): Boolean {
    // v2rayNG X model 1 is a black/petrol design: always dark, regardless of
    // the stored UI-mode setting or the system theme. A light scheme here
    // rendered near-black text on the always-dark hero/cards.
    return true
}

val LocalDarkTheme = compositionLocalOf { false }

@Composable
fun AppTheme(
    darkTheme: Boolean = resolveDarkTheme(),
    content: @Composable () -> Unit
) {
    // Always the X dark scheme: dynamic/light schemes break the black
    // model-1 surfaces (dark text on dark cards). v7 customization studio
    // accent swaps primary/secondary only, keeping the black identity.
    val accent = MmkvManager.decodeSettingsString("pref_x7_accent", "petrol")
    val accentColor = when (accent) {
        "emerald" -> Color(0xFF2EE6A8)
        "cyan" -> Color(0xFF38D6F5)
        "violet" -> Color(0xFFB79CFF)
        "amber" -> Color(0xFFFFC24D)
        else -> Color(0xFF00E0C7)
    }
    val colorScheme = DarkColor.copy(
        primary = accentColor,
        secondary = accentColor.copy(alpha = 0.85f),
        surfaceTint = accentColor,
    )
    val snackbarController = rememberAppSnackbarController()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalAppSnackbar provides snackbarController
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = XShapes,
            typography = XTypography
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AppSnackbarBridge(controller = snackbarController)
                content()
                AppSnackbarHost(hostState = snackbarController.hostState)
            }
        }
    }
}
