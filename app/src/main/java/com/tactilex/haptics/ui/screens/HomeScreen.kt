package com.tactilex.haptics.ui.screens

import android.os.VibrationEffect
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tactilex.haptics.engine.HapticEngine
import com.tactilex.haptics.engine.HapticImpulse
import com.tactilex.haptics.service.HapticLiveService
import com.tactilex.haptics.service.LiveSessionMode
import com.tactilex.haptics.service.LiveSessionState
import com.tactilex.haptics.ui.components.DotMatrixVisualizer
import com.tactilex.haptics.ui.components.StatusLetterTiles

@Composable
fun HomeScreen(
    engine: HapticEngine,
    lastImpulse: HapticImpulse?,
    liveState: LiveSessionState,
    onOpenInspector: () -> Unit,
    onRequestNotifAndStart: (LiveSessionMode) -> Unit
) {
    val context = LocalContext.current
    val caps = engine.capabilities
    var selectedMode by remember { mutableStateOf(liveState.mode) }

    val pulseTransition = rememberInfiniteTransition(label = "btnPulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (liveState.isRunning) 1.07f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringScale"
    )

    val statusWord = when {
        liveState.isRunning && !liveState.isPaused -> "L I V E"
        liveState.isPaused -> "P A U S E"
        lastImpulse != null -> lastImpulse.shortCode
        else -> "R E A D Y"
    }.replace(" ", "")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(10.dp))

        // Top Header (Inspired by ZedSecure top bar)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "TactileX",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "موتور هپتیک اندروید ۱۶ • LRA",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, "Instant THUD")
                        },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Instant THUD",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f, "Inspector")
                            onOpenInspector()
                        },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "مشخصات سخت‌افزار",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Interactive Dot-Matrix LED Visualizer
        DotMatrixVisualizer(
            lastImpulse = lastImpulse,
            isLiveActive = liveState.isRunning,
            engine = engine
        )

        Spacer(Modifier.height(14.dp))

        // Status Letter Tiles
        StatusLetterTiles(
            text = statusWord,
            isActive = liveState.isRunning
        )

        Spacer(Modifier.height(12.dp))

        // Live Update Mode Selector Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(LiveSessionMode.entries) { mode ->
                val active = (if (liveState.isRunning) liveState.mode else selectedMode) == mode
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            selectedMode = mode
                            engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.7f, mode.badge)
                            if (liveState.isRunning) {
                                HapticLiveService.start(context, mode)
                            }
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mode.titleFa,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Big Master Trigger Button (Starts/Stops Android 16 AOD Live Update Session)
        val ringColor by animateColorAsState(
            targetValue = if (liveState.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            label = "ringColor"
        )
        Box(
            modifier = Modifier
                .size(134.dp)
                .scale(ringScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = if (liveState.isRunning) {
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        } else {
                            listOf(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        }
                    )
                )
                .border(2.5.dp, ringColor, CircleShape)
                .pointerInput(liveState.isRunning, selectedMode) {
                    detectTapGestures(
                        onTap = {
                            if (liveState.isRunning) {
                                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, 0.85f, "Stop Live")
                                HapticLiveService.stop(context)
                            } else {
                                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.9f, "Start Live")
                                onRequestNotifAndStart(selectedMode)
                            }
                        },
                        onLongPress = {
                            engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, "Turbo THUD")
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = "شروع لایو آپدیت AOD",
                tint = if (liveState.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = if (liveState.isRunning) liveState.phaseTitle else "شروع جلسه زنده روی AOD و نوار وضعیت",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (liveState.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(18.dp))

        // Bottom Dual Telemetry Cards (Inspired by Upload / Download cards in screenshot 1)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TelemetryCard(
                title = "رزونانس موتور LRA",
                value = "${caps.resonantFrequencyHz.toInt()} Hz",
                sub = if (caps.supportsEnvelope) "PWLE اندروید ۱۶ فعال" else "حالت Waveform فعال",
                icon = Icons.Rounded.GraphicEq,
                modifier = Modifier.weight(1f)
            )
            TelemetryCard(
                title = "پریمیتیو سخت‌افزاری",
                value = "${caps.supportedPrimitiveCount} / 8",
                sub = "پالس‌های اجرا شده: ${engine.totalPulsesFired}",
                icon = Icons.Rounded.Memory,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(104.dp))
    }
}

@Composable
private fun TelemetryCard(
    title: String,
    value: String,
    sub: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = title,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = sub,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            )
        }
    }
}
