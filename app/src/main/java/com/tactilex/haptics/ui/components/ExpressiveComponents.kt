package com.tactilex.haptics.ui.components

import android.os.VibrationEffect
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tactilex.haptics.engine.HapticEngine
import com.tactilex.haptics.engine.HapticImpulse
import kotlinx.coroutines.CancellationException
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Interactive 18x10 Dot-Matrix LED Visualizer (inspired by ZedSecure Home panel)
 * Glows on every haptic impulse AND responds to finger drag with real LRA ticks!
 */
@Composable
fun DotMatrixVisualizer(
    lastImpulse: HapticImpulse?,
    isLiveActive: Boolean,
    engine: HapticEngine,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val offDot = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f)
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow

    val waveAnim = remember { Animatable(1.5f) }
    var touchGrid by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var lastHapticCell by remember { mutableIntStateOf(-1) }

    LaunchedEffect(lastImpulse?.timestamp) {
        if (lastImpulse != null) {
            waveAnim.snapTo(0f)
            waveAnim.animateTo(
                targetValue = 1.6f,
                animationSpec = tween(
                    durationMillis = (lastImpulse.durationMs + 420L).coerceIn(450L, 1400L).toInt(),
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    val cols = 18
    val rows = 9

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(206.dp),
        shape = RoundedCornerShape(30.dp),
        color = surfaceBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 18.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val c = ((offset.x / size.width) * cols).toInt().coerceIn(0, cols - 1)
                            val r = ((offset.y / size.height) * rows).toInt().coerceIn(0, rows - 1)
                            touchGrid = c to r
                            engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.75f, "Matrix Dot")
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { touchGrid = null; lastHapticCell = -1 },
                            onDragCancel = { touchGrid = null; lastHapticCell = -1 }
                        ) { change, _ ->
                            val pos = change.position
                            val c = ((pos.x / size.width) * cols).toInt().coerceIn(0, cols - 1)
                            val r = ((pos.y / size.height) * rows).toInt().coerceIn(0, rows - 1)
                            touchGrid = c to r
                            val cellId = r * cols + c
                            if (cellId != lastHapticCell) {
                                lastHapticCell = cellId
                                val scale = (0.3f + (c.toFloat() / cols) * 0.7f).coerceIn(0.25f, 1.0f)
                                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale, "Grid Sweep")
                            }
                        }
                    }
            ) {
                val cellW = size.width / cols
                val cellH = size.height / rows
                val radius = minOf(cellW, cellH) * 0.32f
                val cx = (cols - 1) / 2f
                val cy = (rows - 1) / 2f
                val maxDist = hypot(cx, cy)
                val waveProgress = waveAnim.value
                val impulseIntensity = lastImpulse?.intensity ?: 0.7f

                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val center = Offset(c * cellW + cellW / 2f, r * cellH + cellH / 2f)
                        val distNorm = hypot(c - cx, r - cy) / maxDist

                        var glow = 0f
                        // Ripple wave from haptic impulse
                        val ringDiff = kotlin.math.abs(distNorm - waveProgress)
                        if (waveProgress < 1.55f && ringDiff < 0.28f) {
                            glow = maxOf(glow, (1f - ringDiff / 0.28f) * impulseIntensity)
                        }

                        // Finger magnetic highlight
                        val tg = touchGrid
                        if (tg != null) {
                            val dTouch = hypot((c - tg.first).toFloat(), (r - tg.second).toFloat())
                            if (dTouch < 2.8f) {
                                glow = maxOf(glow, (1f - dTouch / 2.8f))
                            }
                        }

                        // Subtle idle breathing core when live session active
                        if (isLiveActive && distNorm < 0.45f) {
                            glow = maxOf(glow, (0.45f - distNorm) * 0.85f)
                        }

                        val dotColor = when {
                            glow > 0.75f -> primary
                            glow > 0.35f -> if (isLiveActive) tertiary.copy(alpha = glow) else primary.copy(alpha = glow * 0.9f)
                            glow > 0.08f -> secondary.copy(alpha = glow * 0.8f)
                            else -> offDot
                        }

                        drawCircle(
                            color = dotColor,
                            radius = radius * (1f + glow * 0.28f),
                            center = center
                        )
                    }
                }
            }
        }
    }
}

/**
 * Individual rounded letter tiles (inspired by O F F L I N E in screenshot 1)
 */
@Composable
fun StatusLetterTiles(
    text: String,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val chars = text.uppercase().take(8).toList()
    val tileBg by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "tileBg"
    )
    val tileText by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "tileText"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        chars.forEach { ch ->
            Box(
                modifier = Modifier
                    .size(width = 32.dp, height = 36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tileBg)
                    .border(
                        1.dp,
                        if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ch.toString(),
                    color = tileText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

/**
 * Material 3 Expressive Bento Card with numbered corner & organic flower/clover watermark
 * (directly inspired by screenshot 3!)
 */
enum class ExpressiveShapeStyle { CLOVER, BURST, SQUIRCLE, ARCH }

@Composable
fun ExpressiveBentoCard(
    numberLabel: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    badgeBgColor: Color,
    badgeIconColor: Color,
    shapeStyle: ExpressiveShapeStyle = ExpressiveShapeStyle.CLOVER,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(28.dp),
        color = containerColor
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Expressive organic background watermark shape
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                val watermark = contentColor.copy(alpha = 0.09f)
                val cx = size.width * 0.28f
                val cy = size.height * 0.72f
                val r = minOf(size.width, size.height) * 0.56f
                val path = Path()
                val petals = when (shapeStyle) {
                    ExpressiveShapeStyle.CLOVER -> 4
                    ExpressiveShapeStyle.BURST -> 8
                    ExpressiveShapeStyle.SQUIRCLE -> 3
                    ExpressiveShapeStyle.ARCH -> 6
                }
                val steps = 90
                for (i in 0..steps) {
                    val angle = (2.0 * PI * i / steps)
                    val wave = 1.0 + 0.22 * cos(petals * angle)
                    val px = cx + (r * wave * cos(angle)).toFloat()
                    val py = cy + (r * wave * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color = watermark)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = numberLabel,
                        color = contentColor.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    // Expressive scalloped/rounded icon badge
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(badgeBgColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = badgeIconColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Column {
                    Text(
                        text = title,
                        color = contentColor,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            color = contentColor.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating Pill Bottom Navigation Bar (matching screenshots 1, 2, 3)
 */
data class NavTab(
    val id: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun FloatingPillNavBar(
    tabs: List<NavTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        tonalElevation = 8.dp,
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { idx, tab ->
                val selected = idx == selectedIndex
                val pillBg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    label = "pillBg"
                )
                val pillContent by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "pillContent"
                )

                Row(
                    modifier = Modifier
                        .weight(if (selected) 1.35f else 1f)
                        .clip(CircleShape)
                        .background(pillBg)
                        .clickable { onSelect(idx) }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = pillContent,
                        modifier = Modifier.size(20.dp)
                    )
                    if (selected) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            color = pillContent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * True Android 14/15/16 Predictive Back Gesture Wrapper!
 * Smoothly shrinks, shifts, and rounds corners in real-time as the user swipes from the screen edge,
 * paired with subtle LRA feedback.
 */
@Composable
fun PredictiveBackContainer(
    enabled: Boolean,
    engine: HapticEngine,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    var backProgress by remember { mutableFloatStateOf(0f) }
    var swipeEdge by remember { mutableIntStateOf(0) }

    PredictiveBackHandler(enabled = enabled) { progressFlow ->
        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f, "Back Start")
        try {
            progressFlow.collect { backEvent ->
                backProgress = backEvent.progress
                swipeEdge = backEvent.swipeEdge
            }
            backProgress = 0f
            engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.7f, "Back Commit")
            onBack()
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    val scale by animateFloatAsState(
        targetValue = 1f - (backProgress * 0.12f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "predScale"
    )
    val shiftX = (if (swipeEdge == 0) 1f else -1f) * backProgress * 48f
    val cornerDp = (backProgress * 34f).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = shiftX
                alpha = 1f - (backProgress * 0.18f)
            }
            .clip(RoundedCornerShape(cornerDp))
            .background(MaterialTheme.colorScheme.background)
    ) {
        content()
    }
}
