package com.tactilex.haptics.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tactilex.haptics.engine.HapticEngine
import com.tactilex.haptics.engine.SoundSynth
import com.tactilex.haptics.service.HapticLiveService
import com.tactilex.haptics.service.LiveSessionState
import com.tactilex.haptics.ui.components.ExpressiveBentoCard
import com.tactilex.haptics.ui.components.ExpressiveShapeStyle
import com.tactilex.haptics.ui.components.PredictiveBackContainer
import com.tactilex.haptics.ui.theme.AppThemeMode

enum class SettingsSubPage(val titleFa: String) {
    THEME("رابط کاربری و متریال یو"),
    LIVE_UPDATE("لایو آپدیت نوتیفیکیشن (AOD)"),
    HARDWARE("مشخصات سخت‌افزار موتور LRA"),
    AUDIO_GAIN("صدا و شدت هپتیک")
}

@Composable
fun SettingsScreen(
    engine: HapticEngine,
    themeMode: AppThemeMode,
    onThemeChange: (AppThemeMode) -> Unit,
    liveState: LiveSessionState,
    activeSubPage: SettingsSubPage?,
    onSelectSubPage: (SettingsSubPage?) -> Unit
) {
    if (activeSubPage != null) {
        PredictiveBackContainer(
            enabled = true,
            engine = engine,
            onBack = { onSelectSubPage(null) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        IconButton(onClick = {
                            engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.6f, "Back")
                            onSelectSubPage(null)
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "بازگشت")
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = activeSubPage.titleFa,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(Modifier.height(16.dp))

                when (activeSubPage) {
                    SettingsSubPage.THEME -> ThemeSettingsContent(engine, themeMode, onThemeChange)
                    SettingsSubPage.LIVE_UPDATE -> LiveUpdateSettingsContent(engine, liveState)
                    SettingsSubPage.HARDWARE -> HardwareInspectorContent(engine)
                    SettingsSubPage.AUDIO_GAIN -> AudioGainSettingsContent(engine)
                }
                Spacer(Modifier.height(100.dp))
            }
        }
        return
    }

    // Main Expressive Settings Bento Grid (Matching screenshot 3!)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "تنظیمات",
            fontSize = 30.sp,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "همه تنظیمات تم، لایو آپدیت AOD و کالیبراسیون موتور",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))

        // 01: Theme / Material You
        ExpressiveBentoCard(
            numberLabel = "۰۱",
            title = "رابط کاربری و متریال یو",
            subtitle = themeMode.titleFa,
            icon = Icons.Rounded.Palette,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            badgeBgColor = MaterialTheme.colorScheme.primary,
            badgeIconColor = MaterialTheme.colorScheme.onPrimary,
            shapeStyle = ExpressiveShapeStyle.CLOVER,
            onClick = {
                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.75f, "Theme")
                onSelectSubPage(SettingsSubPage.THEME)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(256.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 02: Android 16 Live Update AOD
            ExpressiveBentoCard(
                numberLabel = "۰۲",
                title = "لایو آپدیت AOD",
                subtitle = if (liveState.isPromotedCapable) "مجوز Promoted فعال است" else "نیاز به فعال‌سازی در تنظیمات اندروید ۱۶",
                icon = Icons.Rounded.NotificationsActive,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                badgeBgColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                badgeIconColor = MaterialTheme.colorScheme.onPrimary,
                shapeStyle = ExpressiveShapeStyle.BURST,
                onClick = {
                    engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.8f, "Live")
                    onSelectSubPage(SettingsSubPage.LIVE_UPDATE)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 03: Hardware Inspector
                ExpressiveBentoCard(
                    numberLabel = "۰۳",
                    title = "سخت‌افزار LRA",
                    subtitle = "${engine.capabilities.resonantFrequencyHz.toInt()}Hz • ${engine.capabilities.supportedPrimitiveCount}/8",
                    icon = Icons.Rounded.Memory,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    badgeBgColor = MaterialTheme.colorScheme.tertiary,
                    badgeIconColor = MaterialTheme.colorScheme.onTertiary,
                    shapeStyle = ExpressiveShapeStyle.SQUIRCLE,
                    onClick = {
                        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f, "HW")
                        onSelectSubPage(SettingsSubPage.HARDWARE)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                // 04: Sound & Global Gain
                ExpressiveBentoCard(
                    numberLabel = "۰۴",
                    title = "صدا و شدت",
                    subtitle = if (SoundSynth.enabled) "صدای سنتز شده روشن" else "بی‌صدا (فقط هپتیک)",
                    icon = Icons.Rounded.VolumeUp,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    badgeBgColor = MaterialTheme.colorScheme.secondary,
                    badgeIconColor = MaterialTheme.colorScheme.onSecondary,
                    shapeStyle = ExpressiveShapeStyle.ARCH,
                    onClick = {
                        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.7f, "Audio")
                        onSelectSubPage(SettingsSubPage.AUDIO_GAIN)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }

        Spacer(Modifier.height(110.dp))
    }
}

@Composable
private fun ThemeSettingsContent(
    engine: HapticEngine,
    current: AppThemeMode,
    onSelect: (AppThemeMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppThemeMode.entries.forEach { mode ->
            val selected = mode == current
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable {
                        onSelect(mode)
                        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f, mode.name)
                    },
                shape = RoundedCornerShape(22.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    if (selected) 1.6.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        mode.titleFa,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        mode.descFa,
                        fontSize = 12.sp,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveUpdateSettingsContent(
    engine: HapticEngine,
    liveState: LiveSessionState
) {
    val context = LocalContext.current
    val canPost = HapticLiveService.canPostPromoted(context)

    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (canPost) "وضعیت: لایو آپدیت (Promoted Ongoing) آماده نمایش روی AOD!" else "وضعیت: نیاز به فعال‌سازی Live Updates در تنظیمات سیستم",
                fontWeight = FontWeight.Bold,
                color = if (canPost) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
            )
            Text(
                text = "در اندروید ۱۶، اپلیکیشن با ProgressStyle چندرنگی و چیپ زنده نوار وضعیت (Short Critical Text) مستقیماً روی Always-On Display و صفحه قفل نشان داده می‌شود.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f, "Settings")
                    try {
                        val intent = Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        context.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        context.startActivity(fallback)
                    }
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("باز کردن صفحه مجوز Live Updates گوشی", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HardwareInspectorContent(engine: HapticEngine) {
    val c = engine.capabilities
    val rows = listOf(
        "نسخه اندروید (SDK)" to "API ${c.sdkInt} (Android ${Build.VERSION.RELEASE})",
        "مدل دستگاه" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "کنترل دامنه (0-255)" to if (c.hasAmplitudeControl) "پشتیبانی کامل ✅" else "خیر ❌",
        "فرکانس رزونانس (F0)" to "${c.resonantFrequencyHz.toInt()} Hz",
        "پشتیبانی PWLE (اندروید ۱۶)" to if (c.supportsEnvelope) "فعال ✅ (حداکثر ${c.envelopeMaxPoints} نقطه)" else "شبیه‌سازی Waveform",
        "بازه فرکانس LRA" to "${c.minFrequencyHz.toInt()} Hz تا ${c.maxFrequencyHz.toInt()} Hz",
        "حداکثر شتاب خروجی" to if (c.maxAccelerationGs > 0f) String.format("%.2f G", c.maxAccelerationGs) else "کالیبره کارخانه",
        "پریمیتیوهای پشتیبانی‌شده" to "${c.supportedPrimitiveCount} از 8 پریمیتیو سخت‌افزاری"
    )

    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { (k, v) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(k, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(v, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
private fun AudioGainSettingsContent(engine: HapticEngine) {
    var soundOn by remember { mutableStateOf(SoundSynth.enabled) }
    var gain by remember { mutableFloatStateOf(engine.globalScale) }

    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("صدای سنتز شده همگام با هپتیک", fontWeight = FontWeight.Bold)
                    Text("افکت صوتی مکانیکی تمیز کنار هر کلیک و ضربه", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = soundOn,
                    onCheckedChange = {
                        soundOn = it
                        SoundSynth.enabled = it
                        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f, "Toggle")
                    }
                )
            }

            Column {
                Text("ضریب شدت سراسری موتور: ${(gain * 100).toInt()}%", fontWeight = FontWeight.Bold)
                Slider(
                    value = gain,
                    onValueChange = {
                        gain = it
                        engine.globalScale = it
                    },
                    onValueChangeFinished = {
                        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, "Gain Test")
                    },
                    valueRange = 0.25f..1.0f
                )
            }
        }
    }
}
