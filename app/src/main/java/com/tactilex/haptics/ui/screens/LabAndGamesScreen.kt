package com.tactilex.haptics.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.VibrationEffect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tactilex.haptics.engine.ComposerStep
import com.tactilex.haptics.engine.HapticEngine
import com.tactilex.haptics.engine.PwleNode
import com.tactilex.haptics.ui.components.ExpressiveBentoCard
import com.tactilex.haptics.ui.components.ExpressiveShapeStyle
import com.tactilex.haptics.ui.components.PredictiveBackContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class LabModule(val titleFa: String) {
    SAFE_CRACKER("گاوصندوق مکانیکی"),
    PWLE_STUDIO("استودیو موج PWLE و ترکیب"),
    FIDGET_DECK("میز فیجت و کلیدهای فیزیکی"),
    GRAVITY_ARENA("میدان گرانش سنسوردار"),
    BLIND_MEMORY("حافظه لمسی چشمان بسته")
}

@Composable
fun LabAndGamesScreen(
    engine: HapticEngine,
    activeModule: LabModule?,
    onSelectModule: (LabModule?) -> Unit
) {
    if (activeModule != null) {
        PredictiveBackContainer(
            enabled = true,
            engine = engine,
            onBack = { onSelectModule(null) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        IconButton(onClick = {
                            engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.6f, "Back")
                            onSelectModule(null)
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "بازگشت")
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = activeModule.titleFa,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "برای بازگشت با انیمیشن، از لبه صفحه بکشید (Predictive Back)",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                when (activeModule) {
                    LabModule.SAFE_CRACKER -> SafeCrackerGame(engine)
                    LabModule.PWLE_STUDIO -> PwleComposerStudio(engine)
                    LabModule.FIDGET_DECK -> FidgetDeckScreen(engine)
                    LabModule.GRAVITY_ARENA -> GravityArenaGame(engine)
                    LabModule.BLIND_MEMORY -> BlindMemoryGame(engine)
                }
            }
        }
        return
    }

    // Main Expressive Bento Grid (Directly inspired by screenshot 3!)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "آزمایشگاه و بازی‌ها",
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "ویجت‌های فیزیکی، استودیو ساخت موج و بازی‌های هپتیکی",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))

        // Card 01 - Full Width Hero (like Card 01 in screenshot 3)
        ExpressiveBentoCard(
            numberLabel = "۰۱",
            title = "گاوصندوق مکانیکی",
            subtitle = "ولوم چرخان دقیق با LOW_TICK و ضربه THUD روی رمز مخفی",
            icon = Icons.Rounded.LockOpen,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            badgeBgColor = MaterialTheme.colorScheme.primary,
            badgeIconColor = MaterialTheme.colorScheme.onPrimary,
            shapeStyle = ExpressiveShapeStyle.CLOVER,
            onClick = {
                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f, "Safe")
                onSelectModule(LabModule.SAFE_CRACKER)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp)
        )

        Spacer(Modifier.height(12.dp))

        // Asymmetric Bento Row (Cards 02 tall + 03 & 04 stacked — exact layout of screenshot 3!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(276.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left/Right Tall Card 02
            ExpressiveBentoCard(
                numberLabel = "۰۲",
                title = "استودیو موج PWLE",
                subtitle = "طراحی گراف فرکانس، تیزی و زنجیره پریمیتیوها",
                icon = Icons.Rounded.Tune,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                badgeBgColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                badgeIconColor = MaterialTheme.colorScheme.onPrimary,
                shapeStyle = ExpressiveShapeStyle.BURST,
                onClick = {
                    engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.85f, "Studio")
                    onSelectModule(LabModule.PWLE_STUDIO)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )

            // Stacked Cards 03 & 04
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpressiveBentoCard(
                    numberLabel = "۰۳",
                    title = "میز فیجت فیزیکی",
                    subtitle = "کیبورد، اهرم، اسپینر",
                    icon = Icons.Rounded.Extension,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    badgeBgColor = MaterialTheme.colorScheme.tertiary,
                    badgeIconColor = MaterialTheme.colorScheme.onTertiary,
                    shapeStyle = ExpressiveShapeStyle.SQUIRCLE,
                    onClick = {
                        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f, "Fidget")
                        onSelectModule(LabModule.FIDGET_DECK)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                ExpressiveBentoCard(
                    numberLabel = "۰۴",
                    title = "میدان گرانش",
                    subtitle = "توپ فلزی با شتاب‌سنج",
                    icon = Icons.Rounded.SportsBasketball,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    badgeBgColor = MaterialTheme.colorScheme.secondary,
                    badgeIconColor = MaterialTheme.colorScheme.onSecondary,
                    shapeStyle = ExpressiveShapeStyle.ARCH,
                    onClick = {
                        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.9f, "Gravity")
                        onSelectModule(LabModule.GRAVITY_ARENA)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Card 05 Full Width
        ExpressiveBentoCard(
            numberLabel = "۰۵",
            title = "حافظه لمسی (چشمان بسته)",
            subtitle = "تشخیص و تکرار توالی THUD، SPIN، TICK و QUICK_RISE فقط از روی حس دست!",
            icon = Icons.Rounded.Psychology,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            badgeBgColor = MaterialTheme.colorScheme.primaryContainer,
            badgeIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shapeStyle = ExpressiveShapeStyle.CLOVER,
            onClick = {
                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_SPIN, 0.85f, "Memory")
                onSelectModule(LabModule.BLIND_MEMORY)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
        )

        Spacer(Modifier.height(110.dp))
    }
}

// ==============================================================================
// SUB-SCREEN 01: Mechanical Safe Cracker Game
// ==============================================================================
@Composable
private fun SafeCrackerGame(engine: HapticEngine) {
    var level by remember { mutableIntStateOf(1) }
    var targetPin by remember { mutableIntStateOf(Random.nextInt(0, 36)) }
    var dialAngle by remember { mutableFloatStateOf(0f) }
    var currentNotch by remember { mutableIntStateOf(0) }
    var unlockedPins by remember { mutableIntStateOf(0) }
    val pinsNeeded = (level + 1).coerceAtMost(5)
    var statusMsg by remember { mutableStateOf("ولوم را آرام بچرخانید تا ضربه سنگین THUD پین مخفی را حس کنید!") }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    "مرحله $level • پین $unlockedPins از $pinsNeeded",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(
                    "شماره فعلی: ${currentNotch.toString().padStart(2, '0')}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // Precision Rotary Dial
        var prevDragAngle by remember { mutableFloatStateOf(0f) }
        Canvas(
            modifier = Modifier
                .size(270.dp)
                .pointerInput(targetPin, level) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    detectDragGestures(
                        onDragStart = { offset ->
                            prevDragAngle = atan2(offset.y - center.y, offset.x - center.x) * (180f / PI.toFloat())
                        }
                    ) { change, _ ->
                        val pos = change.position
                        val curA = atan2(pos.y - center.y, pos.x - center.x) * (180f / PI.toFloat())
                        var delta = curA - prevDragAngle
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        prevDragAngle = curA
                        dialAngle = (dialAngle + delta + 360f) % 360f
                        val notch = ((dialAngle / 10f).roundToInt()) % 36
                        if (notch != currentNotch) {
                            currentNotch = notch
                            val dist = minOf(abs(notch - targetPin), 36 - abs(notch - targetPin))
                            when {
                                dist == 0 -> engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, "LOCK PIN!")
                                dist == 1 -> engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f, "Near Pin")
                                dist <= 3 -> engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.65f, "Warm")
                                else -> engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.32f, "Notch")
                            }
                        }
                    }
                }
        ) {
            val r = size.minDimension / 2f
            drawCircle(color = surfaceHigh, radius = r)
            drawCircle(color = primary.copy(alpha = 0.25f), radius = r - 6.dp.toPx(), style = Stroke(3.dp.toPx()))

            // 36 precision ticks
            for (i in 0 until 36) {
                val deg = (i * 10f + dialAngle - 90f) * (PI / 180.0)
                val isMajor = i % 3 == 0
                val inner = r - (if (isMajor) 26.dp.toPx() else 16.dp.toPx())
                val outer = r - 8.dp.toPx()
                drawLine(
                    color = if (isMajor) primary else Color.Gray.copy(alpha = 0.55f),
                    start = Offset(center.x + (inner * cos(deg)).toFloat(), center.y + (inner * sin(deg)).toFloat()),
                    end = Offset(center.x + (outer * cos(deg)).toFloat(), center.y + (outer * sin(deg)).toFloat()),
                    strokeWidth = if (isMajor) 3.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            // Top static indicator needle
            drawCircle(color = secondary, radius = 7.dp.toPx(), center = Offset(center.x, 12.dp.toPx()))
            // Center knob
            drawCircle(color = primary.copy(alpha = 0.18f), radius = r * 0.42f)
            drawCircle(color = primary, radius = 10.dp.toPx())
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = statusMsg,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))

        Button(
            onClick = {
                val dist = minOf(abs(currentNotch - targetPin), 36 - abs(currentNotch - targetPin))
                if (dist == 0) {
                    unlockedPins++
                    if (unlockedPins >= pinsNeeded) {
                        engine.playItem(engine.allItems.first { it.id == "comp_safe" })
                        level++
                        unlockedPins = 0
                        targetPin = Random.nextInt(0, 36)
                        statusMsg = "ایول! گاوصندوق مرحله ${level - 1} باز شد! وارد مرحله $level شدی 🔓"
                    } else {
                        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.95f, "Pin OK")
                        targetPin = Random.nextInt(0, 36)
                        statusMsg = "عالی! پین قفل شد. حالا پین بعدی رو با حس THUD پیدا کن!"
                    }
                } else {
                    engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, 0.9f, "Wrong")
                    statusMsg = "خطا! هنوز ${dist} دندانه با پین واقعی فاصله داری."
                }
            },
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Icon(Icons.Rounded.LockOpen, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("ثبت پین فعلی (${currentNotch.toString().padStart(2, '0')})", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(90.dp))
    }
}

// ==============================================================================
// SUB-SCREEN 02: PWLE Envelope & Primitive Composer Studio
// ==============================================================================
@Composable
private fun PwleComposerStudio(engine: HapticEngine) {
    // 4 interactive control points for Android 16 BasicEnvelopeBuilder!
    val intensities = remember { mutableStateListOf(0.85f, 0.35f, 1.0f, 0.0f) }
    val sharpnesses = remember { mutableStateListOf(0.25f, 0.65f, 0.95f, 0.15f) }
    var segmentMs by remember { mutableFloatStateOf(160f) }

    // Primitive sequence builder
    val primSteps = remember {
        mutableStateListOf(
            ComposerStep(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, 0.8f, 0),
            ComposerStep(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 30),
            ComposerStep(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f, 50)
        )
    }

    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Section A: Interactive PWLE Envelope Sculptor
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("۱. طراح موج پیوسته PWLE (اندروید ۱۶)", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text("نقاط موج را تنظیم کنید تا شدت (ارتفاع) و تیزی/فرکانس زنده بسازید", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))

                // Live Curve Preview Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .padding(12.dp)
                ) {
                    val pathI = Path()
                    val pathS = Path()
                    val count = intensities.size
                    for (i in 0 until count) {
                        val x = (i.toFloat() / (count - 1)) * size.width
                        val yI = size.height * (1f - intensities[i])
                        val yS = size.height * (1f - sharpnesses[i])
                        if (i == 0) {
                            pathI.moveTo(x, yI)
                            pathS.moveTo(x, yS)
                        } else {
                            pathI.lineTo(x, yI)
                            pathS.lineTo(x, yS)
                        }
                        drawCircle(primary, 6.dp.toPx(), Offset(x, yI))
                        drawCircle(tertiary, 4.dp.toPx(), Offset(x, yS))
                    }
                    drawPath(pathI, primary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(pathS, tertiary.copy(alpha = 0.7f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                }

                Spacer(Modifier.height(10.dp))
                for (idx in 0..2) {
                    Text(
                        "نقطه ${idx + 1} • شدت ${(intensities[idx] * 100).toInt()}% • تیزی/هرتز ${(sharpnesses[idx] * 100).toInt()}%",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Slider(
                            value = intensities[idx],
                            onValueChange = { intensities[idx] = it },
                            modifier = Modifier.weight(1f)
                        )
                        Slider(
                            value = sharpnesses[idx],
                            onValueChange = { sharpnesses[idx] = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text("مدت هر مرحله: ${segmentMs.toInt()} ms", fontSize = 12.sp)
                Slider(value = segmentMs, onValueChange = { segmentMs = it }, valueRange = 40f..450f)

                Button(
                    onClick = {
                        val nodes = intensities.indices.map { i ->
                            PwleNode(intensities[i], sharpnesses[i], segmentMs.toLong())
                        }
                        engine.playBasicEnvelope(sharpnesses[0], nodes, "Custom PWLE", "CPWLE")
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("اجرای موج PWLE طراحی‌شده", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Section B: Multi-Primitive Chain Composer
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("۲. سازنده زنجیره پریمیتیو (Composition)", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))

                val options = listOf(
                    "THUD" to VibrationEffect.Composition.PRIMITIVE_THUD,
                    "CLICK" to VibrationEffect.Composition.PRIMITIVE_CLICK,
                    "SPIN" to VibrationEffect.Composition.PRIMITIVE_SPIN,
                    "QRISE" to VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                    "SRISE" to VibrationEffect.Composition.PRIMITIVE_SLOW_RISE,
                    "QFALL" to VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
                    "TICK" to VibrationEffect.Composition.PRIMITIVE_TICK,
                    "LTICK" to VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                )

                // Add buttons grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.take(4).forEach { (name, id) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    primSteps.add(ComposerStep(id, 0.9f, 40))
                                    engine.playPrimitive(id, 0.7f, name)
                                },
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                "+$name",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.drop(4).forEach { (name, id) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    primSteps.add(ComposerStep(id, 0.9f, 40))
                                    engine.playPrimitive(id, 0.7f, name)
                                },
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                "+$name",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                primSteps.forEachIndexed { idx, step ->
                    val label = options.find { it.second == step.primitiveId }?.first ?: "PRIM"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${idx + 1}. $label • تاخیر ${step.delayMs}ms • شدت ${(step.scale * 100).toInt()}%",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        IconButton(onClick = { primSteps.removeAt(idx) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { engine.playCustomComposition(primSteps.toList(), "Custom Chain") },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("اجرای زنجیره (${primSteps.size} مرحله)", fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(90.dp))
    }
}

// ==============================================================================
// SUB-SCREEN 03: Physical Fidget Deck (Mechanical Keys, Lever, Slider, Plasma Charge)
// ==============================================================================
@Composable
private fun FidgetDeckScreen(engine: HapticEngine) {
    var leverOn by remember { mutableStateOf(false) }
    var magStep by remember { mutableIntStateOf(3) }
    var chargeLevel by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. 4 Mechanical Keyboard Switches
        Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("کیبورد مکانیکی (۴ نوع سوئیچ)", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        Triple("Blue", VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f),
                        Triple("Brown", VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.85f),
                        Triple("Silver", VibrationEffect.Composition.PRIMITIVE_TICK, 0.7f),
                        Triple("Heavy", VibrationEffect.Composition.PRIMITIVE_THUD, 0.95f)
                    ).forEach { (name, prim, sc) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { engine.playPrimitive(prim, sc, "Switch $name") },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(name, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }

        // 2. Heavy Industrial Lever
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .clickable {
                    leverOn = !leverOn
                    if (leverOn) {
                        engine.playCustomComposition(
                            listOf(
                                ComposerStep(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.8f, 0),
                                ComposerStep(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 18)
                            ),
                            "Lever ON"
                        )
                    } else {
                        engine.playCustomComposition(
                            listOf(
                                ComposerStep(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, 0.85f, 0),
                                ComposerStep(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f, 20)
                            ),
                            "Lever OFF"
                        )
                    }
                },
            shape = RoundedCornerShape(26.dp),
            color = if (leverOn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("اهرم برق صنعتی سنگین", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Text(if (leverOn) "وضعیت: متصل (ON • THUD)" else "وضعیت: قطع (OFF • FALL)", fontSize = 12.sp)
                }
                Surface(
                    shape = CircleShape,
                    color = if (leverOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = if (leverOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 3. Magnetic 7-Detent Slider
        Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("اسلایدر مغناطیسی ۷ پله (پله: ${magStep + 1})", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Slider(
                    value = magStep.toFloat(),
                    onValueChange = { v ->
                        val next = v.roundToInt()
                        if (next != magStep) {
                            magStep = next
                            val prim = if (next == 0 || next == 6) VibrationEffect.Composition.PRIMITIVE_THUD
                            else VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                            engine.playPrimitive(prim, 0.5f + next * 0.08f, "Detent $next")
                        }
                    },
                    valueRange = 0f..6f,
                    steps = 5
                )
            }
        }

        // 4. Hold-to-Charge Plasma Reactor
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(28.dp))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            val job = scope.launch {
                                chargeLevel = 0.1f
                                while (chargeLevel < 1f) {
                                    engine.playPrimitive(
                                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                                        (0.25f + chargeLevel * 0.75f).coerceAtMost(1f),
                                        "Charging"
                                    )
                                    chargeLevel = (chargeLevel + 0.12f).coerceAtMost(1f)
                                    delay((140 - chargeLevel * 95).toLong().coerceAtLeast(35L))
                                }
                                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, "DISCHARGE!")
                            }
                            tryAwaitRelease()
                            job.cancel()
                            if (chargeLevel > 0.35f) {
                                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, chargeLevel, "Release")
                            }
                            chargeLevel = 0f
                        }
                    )
                },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (chargeLevel > 0f) "شارژ پلاسما: ${(chargeLevel * 100).toInt()}%" else "راکتور پلاسما (انگشت را نگه دارید!)",
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        "با نگه داشتن، سرعت و شدت ضربان صعودی می‌شود",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        Spacer(Modifier.height(90.dp))
    }
}

// ==============================================================================
// SUB-SCREEN 04: Real Accelerometer Gravity Physics Arena
// ==============================================================================
@Composable
private fun GravityArenaGame(engine: HapticEngine) {
    val context = LocalContext.current
    var ax by remember { mutableFloatStateOf(0f) }
    var ay by remember { mutableFloatStateOf(0f) }
    var bx by remember { mutableFloatStateOf(0.5f) }
    var by by remember { mutableFloatStateOf(0.5f) }
    var vx by remember { mutableFloatStateOf(0f) }
    var vy by remember { mutableFloatStateOf(0f) }
    var bounceCount by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                ax = -event.values[0] * 0.0014f
                ay = event.values[1] * 0.0014f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sm.registerListener(listener, acc, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(listener) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            vx = (vx + ax) * 0.985f
            vy = (vy + ay) * 0.985f
            bx += vx
            by += vy
            val speed = hypot(vx, vy)
            var hit = false
            if (bx < 0.08f) { bx = 0.08f; vx = -vx * 0.78f; hit = true }
            if (bx > 0.92f) { bx = 0.92f; vx = -vx * 0.78f; hit = true }
            if (by < 0.08f) { by = 0.08f; vy = -vy * 0.78f; hit = true }
            if (by > 0.92f) { by = 0.92f; vy = -vy * 0.78f; hit = true }
            if (hit && speed > 0.008f) {
                bounceCount++
                val scale = (speed * 22f).coerceIn(0.25f, 1.0f)
                engine.playPrimitive(
                    if (scale > 0.6f) VibrationEffect.Composition.PRIMITIVE_THUD else VibrationEffect.Composition.PRIMITIVE_CLICK,
                    scale,
                    "Wall Impact"
                )
            }
            delay(16L)
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "گوشی را کج کنید تا گوی فلزی به دیواره‌ها بکوبد! • برخوردها: $bounceCount",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp),
            shape = RoundedCornerShape(30.dp),
            color = surfaceLow,
            border = BorderStroke(2.dp, primary.copy(alpha = 0.45f))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val tx = offset.x / size.width
                            val ty = offset.y / size.height
                            vx += (tx - bx) * 0.08f
                            vy += (ty - by) * 0.08f
                            engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.7f, "Kick")
                        }
                    }
            ) {
                val ballCenter = Offset(bx * size.width, by * size.height)
                drawCircle(color = primary.copy(alpha = 0.22f), radius = 36.dp.toPx(), center = ballCenter)
                drawCircle(color = primary, radius = 22.dp.toPx(), center = ballCenter)
                drawCircle(color = Color.White.copy(alpha = 0.7f), radius = 6.dp.toPx(), center = Offset(ballCenter.x - 7.dp.toPx(), ballCenter.y - 7.dp.toPx()))
            }
        }
    }
}

// ==============================================================================
// SUB-SCREEN 05: Blind Pulse Memory Game (Simon Says by Haptic Texture!)
// ==============================================================================
@Composable
private fun BlindMemoryGame(engine: HapticEngine) {
    val scope = rememberCoroutineScope()
    val pads = listOf(
        Triple("THUD (سنگین)", VibrationEffect.Composition.PRIMITIVE_THUD, MaterialTheme.colorScheme.primaryContainer),
        Triple("SPIN (چرخشی)", VibrationEffect.Composition.PRIMITIVE_SPIN, MaterialTheme.colorScheme.secondaryContainer),
        Triple("Q-RISE (صعودی)", VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, MaterialTheme.colorScheme.tertiaryContainer),
        Triple("TICK (تیز)", VibrationEffect.Composition.PRIMITIVE_TICK, MaterialTheme.colorScheme.surfaceContainerHigh)
    )

    val sequence = remember { mutableStateListOf<Int>() }
    var userIndex by remember { mutableIntStateOf(0) }
    var playingDemo by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("روی «شروع راند» بزنید، چشم‌ها را ببندید و فقط از روی جنس لرزش تکرار کنید!") }

    fun playSequence() {
        scope.launch {
            playingDemo = true
            status = "در حال پخش الگو... فقط حس کنید!"
            delay(350)
            for (idx in sequence) {
                engine.playPrimitive(pads[idx].second, 1.0f, pads[idx].first)
                delay(520)
            }
            playingDemo = false
            status = "نوبت شماست! (${sequence.size} ضربه)"
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("امتیاز فعلی: $score", fontSize = 22.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
        Text(status, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            for (i in 0..1) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(110.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(enabled = !playingDemo) {
                            engine.playPrimitive(pads[i].second, 1.0f, pads[i].first)
                            if (sequence.isNotEmpty()) {
                                if (sequence[userIndex] == i) {
                                    userIndex++
                                    if (userIndex >= sequence.size) {
                                        score++
                                        userIndex = 0
                                        sequence.add(Random.nextInt(4))
                                        playSequence()
                                    }
                                } else {
                                    status = "اشتباه شد! امتیاز نهایی: $score — دوباره شروع کنید"
                                    sequence.clear()
                                    score = 0
                                    userIndex = 0
                                }
                            }
                        },
                    color = pads[i].third
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(pads[i].first, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            for (i in 2..3) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(110.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(enabled = !playingDemo) {
                            engine.playPrimitive(pads[i].second, 1.0f, pads[i].first)
                            if (sequence.isNotEmpty()) {
                                if (sequence[userIndex] == i) {
                                    userIndex++
                                    if (userIndex >= sequence.size) {
                                        score++
                                        userIndex = 0
                                        sequence.add(Random.nextInt(4))
                                        playSequence()
                                    }
                                } else {
                                    status = "اشتباه شد! امتیاز نهایی: $score — دوباره شروع کنید"
                                    sequence.clear()
                                    score = 0
                                    userIndex = 0
                                }
                            }
                        },
                    color = pads[i].third
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(pads[i].first, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
            }
        }

        Button(
            onClick = {
                sequence.clear()
                score = 0
                userIndex = 0
                sequence.add(Random.nextInt(4))
                sequence.add(Random.nextInt(4))
                playSequence()
            },
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("شروع راند جدید", fontWeight = FontWeight.Bold)
        }
    }
}
