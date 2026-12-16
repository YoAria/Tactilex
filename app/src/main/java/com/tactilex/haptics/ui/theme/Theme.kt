package com.tactilex.haptics.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class AppThemeMode(val titleFa: String, val descFa: String) {
    AMOLED_DYNAMIC("متریال یو + مشکی خالص AMOLED", "رنگ پویا از والپیپر گوشی روی پس‌زمینه کاملاً مشکی"),
    MATERIAL_YOU_AUTO("متریال یو خودکار سیستم", "هماهنگ کامل با تم روشن/تاریک و والپیپر اندروید"),
    EXPRESSIVE_CRIMSON("نئون تاریک (الهام‌گرفته از Zed)", "مشکی عمیق با کنتراست قرمز و لیمویی")
}

private val ExpressiveDarkFallback = darkColorScheme(
    primary = Color(0xFFD2FF4E),
    onPrimary = Color(0xFF141B00),
    primaryContainer = Color(0xFF2F3D0B),
    onPrimaryContainer = Color(0xFFE7FF9E),
    secondary = Color(0xFFFF2E4C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF47121C),
    onSecondaryContainer = Color(0xFFFFD9DE),
    tertiary = Color(0xFF7DD3FC),
    onTertiary = Color(0xFF002433),
    background = Color(0xFF060709),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF0F1116),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF191C24),
    onSurfaceVariant = Color(0xFFA1A7B4),
    outline = Color(0xFF2B303D)
)

private val ExpressiveLightFallback = lightColorScheme(
    primary = Color(0xFF4A6600),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2FF4E),
    onPrimaryContainer = Color(0xFF141B00),
    secondary = Color(0xFFD91E3C),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF121418),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121418),
    surfaceVariant = Color(0xFFEAECEF),
    onSurfaceVariant = Color(0xFF4B5260)
)

@Composable
fun TactileXTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = when (themeMode) {
        AppThemeMode.AMOLED_DYNAMIC -> {
            val base = if (supportsDynamic) dynamicDarkColorScheme(context) else ExpressiveDarkFallback
            base.copy(
                background = Color(0xFF040507),
                surface = Color(0xFF0D0F13),
                surfaceContainerLowest = Color(0xFF040507),
                surfaceContainerLow = Color(0xFF0C0E12),
                surfaceContainer = Color(0xFF12151B),
                surfaceContainerHigh = Color(0xFF181C24),
                surfaceContainerHighest = Color(0xFF202530)
            )
        }
        AppThemeMode.MATERIAL_YOU_AUTO -> {
            if (supportsDynamic) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) ExpressiveDarkFallback else ExpressiveLightFallback
            }
        }
        AppThemeMode.EXPRESSIVE_CRIMSON -> ExpressiveDarkFallback
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
