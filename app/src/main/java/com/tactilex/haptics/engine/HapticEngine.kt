package com.tactilex.haptics.engine

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

enum class HapticCategory(val titleFa: String, val badge: String) {
    PRIMITIVE("پریمیتیو LRA", "HW"),
    PWLE_ENVELOPE("موج PWLE اندروید ۱۶", "PWLE"),
    COMPOSITION("ترکیبی فیزیکی", "COMP"),
    PREDEFINED("پیش‌فرض سیستم", "OS"),
    WAVEFORM("موج دامنه‌دار", "AMP"),
    VIEW_CONSTANT("ثابت‌های رابط کاربری", "UI")
}

data class HapticImpulse(
    val label: String,
    val shortCode: String,
    val intensity: Float,
    val durationMs: Long,
    val freqHintHz: Float,
    val timestamp: Long = System.currentTimeMillis()
)

data class HardwareCapabilities(
    val sdkInt: Int,
    val hasVibrator: Boolean,
    val hasAmplitudeControl: Boolean,
    val resonantFrequencyHz: Float,
    val supportsEnvelope: Boolean,
    val envelopeMaxPoints: Int,
    val envelopeMinDurationMs: Long,
    val minFrequencyHz: Float,
    val maxFrequencyHz: Float,
    val maxAccelerationGs: Float,
    val supportedPrimitives: Map<Int, Boolean>,
    val supportedPredefined: Map<Int, Boolean>
) {
    val supportedPrimitiveCount: Int get() = supportedPrimitives.values.count { it }
}

data class HapticItem(
    val id: String,
    val nameFa: String,
    val techName: String,
    val descriptionFa: String,
    val category: HapticCategory,
    val shortTag: String,
    val strengthBars: Int, // 1..4
    val defaultDurationMs: Long,
    val freqHintHz: Float,
    val toneType: SoundSynth.ToneType,
    val primitiveId: Int? = null,
    val viewConstant: Int? = null,
    val predefinedId: Int? = null
)

data class ComposerStep(
    val primitiveId: Int,
    val scale: Float,
    val delayMs: Int
)

data class PwleNode(
    val intensity: Float, // 0..1
    val sharpness: Float, // 0..1
    val durationMs: Long
)

class HapticEngine(private val context: Context) {

    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vm.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    private val _impulses = MutableSharedFlow<HapticImpulse>(extraBufferCapacity = 32)
    val impulses: SharedFlow<HapticImpulse> = _impulses.asSharedFlow()

    @Volatile
    var globalScale: Float = 1.0f

    @Volatile
    var totalPulsesFired: Int = 0
        private set

    val capabilities: HardwareCapabilities by lazy { inspectHardware() }

    val allItems: List<HapticItem> by lazy { buildCompleteCatalog() }

    private fun inspectHardware(): HardwareCapabilities {
        val sdk = Build.VERSION.SDK_INT
        val hasVib = vibrator.hasVibrator()
        val hasAmp = vibrator.hasAmplitudeControl()

        val resonant = if (sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { vibrator.resonantFrequency }.getOrDefault(Float.NaN)
        } else Float.NaN

        var supportsEnv = false
        var envMaxPts = 0
        var envMinDur = 20L
        var minF = 50f
        var maxF = 240f
        var maxAcc = 0f

        if (sdk >= 36) {
            runCatching {
                supportsEnv = vibrator.areEnvelopeEffectsSupported()
                val info = vibrator.envelopeEffectInfo
                envMaxPts = info.maxSize
                envMinDur = info.minControlPointDurationMillis.coerceAtLeast(10L)
                val profile = vibrator.frequencyProfile
                if (profile != null) {
                    minF = profile.minFrequencyHz.takeIf { !it.isNaN() && it > 0f } ?: 50f
                    maxF = profile.maxFrequencyHz.takeIf { !it.isNaN() && it > minF } ?: 240f
                    maxAcc = profile.maxOutputAccelerationGs.takeIf { !it.isNaN() } ?: 0f
                }
            }
        }

        val allPrimitiveIds = listOf(
            VibrationEffect.Composition.PRIMITIVE_CLICK,
            VibrationEffect.Composition.PRIMITIVE_THUD,
            VibrationEffect.Composition.PRIMITIVE_SPIN,
            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
            VibrationEffect.Composition.PRIMITIVE_SLOW_RISE,
            VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
            VibrationEffect.Composition.PRIMITIVE_TICK,
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        )

        val primMap = if (sdk >= Build.VERSION_CODES.R) {
            runCatching {
                val res = vibrator.arePrimitivesSupported(*allPrimitiveIds.toIntArray())
                allPrimitiveIds.indices.associate { idx -> allPrimitiveIds[idx] to res[idx] }
            }.getOrElse { allPrimitiveIds.associateWith { false } }
        } else {
            allPrimitiveIds.associateWith { false }
        }

        val predefIds = listOf(
            VibrationEffect.EFFECT_CLICK,
            VibrationEffect.EFFECT_DOUBLE_CLICK,
            VibrationEffect.EFFECT_HEAVY_CLICK,
            VibrationEffect.EFFECT_TICK
        )
        val predefMap = if (sdk >= Build.VERSION_CODES.R) {
            runCatching {
                val res = vibrator.areEffectsSupported(*predefIds.toIntArray())
                predefIds.indices.associate { idx ->
                    predefIds[idx] to (res[idx] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES)
                }
            }.getOrElse { predefIds.associateWith { true } }
        } else {
            predefIds.associateWith { true }
        }

        return HardwareCapabilities(
            sdkInt = sdk,
            hasVibrator = hasVib,
            hasAmplitudeControl = hasAmp,
            resonantFrequencyHz = if (resonant.isNaN() || resonant <= 0f) 150f else resonant,
            supportsEnvelope = supportsEnv,
            envelopeMaxPoints = envMaxPts,
            envelopeMinDurationMs = envMinDur,
            minFrequencyHz = minF,
            maxFrequencyHz = maxF,
            maxAccelerationGs = maxAcc,
            supportedPrimitives = primMap,
            supportedPredefined = predefMap
        )
    }

    fun cancel() {
        runCatching { vibrator.cancel() }
    }

    private fun vibrateEffect(effect: VibrationEffect) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_TOUCH)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                vibrator.vibrate(effect)
            }
        }
    }

    private fun emitImpulse(label: String, shortCode: String, intensity: Float, durationMs: Long, freqHz: Float, tone: SoundSynth.ToneType) {
        totalPulsesFired++
        _impulses.tryEmit(
            HapticImpulse(
                label = label,
                shortCode = shortCode,
                intensity = (intensity * globalScale).coerceIn(0.1f, 1.0f),
                durationMs = durationMs,
                freqHintHz = freqHz
            )
        )
        SoundSynth.play(tone, (intensity * globalScale).coerceIn(0.15f, 1.0f))
    }

    fun playPrimitive(primitiveId: Int, scale: Float = 1.0f, label: String = "PRIMITIVE") {
        val adjScale = (scale * globalScale).coerceIn(0.05f, 1.0f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            capabilities.supportedPrimitives[primitiveId] == true
        ) {
            val comp = VibrationEffect.startComposition()
                .addPrimitive(primitiveId, adjScale)
                .compose()
            vibrateEffect(comp)
        } else {
            val amp = (adjScale * 255).roundToInt().coerceIn(20, 255)
            val dur = when (primitiveId) {
                VibrationEffect.Composition.PRIMITIVE_THUD -> 45L
                VibrationEffect.Composition.PRIMITIVE_SLOW_RISE -> 160L
                VibrationEffect.Composition.PRIMITIVE_SPIN -> 120L
                VibrationEffect.Composition.PRIMITIVE_TICK -> 10L
                else -> 22L
            }
            vibrateEffect(VibrationEffect.createOneShot(dur, amp))
        }
        val (code, freq, tone) = when (primitiveId) {
            VibrationEffect.Composition.PRIMITIVE_THUD -> Triple("THUD", 75f, SoundSynth.ToneType.THUD)
            VibrationEffect.Composition.PRIMITIVE_SPIN -> Triple("SPIN", 110f, SoundSynth.ToneType.SPIN)
            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE -> Triple("QRISE", 190f, SoundSynth.ToneType.RISE)
            VibrationEffect.Composition.PRIMITIVE_SLOW_RISE -> Triple("SRISE", 160f, SoundSynth.ToneType.RISE)
            VibrationEffect.Composition.PRIMITIVE_QUICK_FALL -> Triple("QFALL", 90f, SoundSynth.ToneType.FALL)
            VibrationEffect.Composition.PRIMITIVE_TICK -> Triple("TICK", 230f, SoundSynth.ToneType.TICK)
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK -> Triple("LTICK", 125f, SoundSynth.ToneType.TICK)
            else -> Triple("CLICK", 175f, SoundSynth.ToneType.CLICK)
        }
        emitImpulse(label, code, adjScale, 120L, freq, tone)
    }

    fun playCustomComposition(steps: List<ComposerStep>, label: String = "CUSTOM") {
        if (steps.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val builder = VibrationEffect.startComposition()
            var anyAdded = false
            steps.forEach { step ->
                val prim = if (capabilities.supportedPrimitives[step.primitiveId] == true) {
                    step.primitiveId
                } else {
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                }
                if (capabilities.supportedPrimitives[prim] == true) {
                    builder.addPrimitive(
                        prim,
                        (step.scale * globalScale).coerceIn(0.05f, 1.0f),
                        step.delayMs.coerceAtLeast(0)
                    )
                    anyAdded = true
                }
            }
            if (anyAdded) {
                vibrateEffect(builder.compose())
                emitImpulse(label, "COMP", 0.9f, (steps.size * 90L).coerceAtMost(800L), 140f, SoundSynth.ToneType.CLICK)
                return
            }
        }
        // Fallback waveform
        val timings = LongArray(steps.size * 2)
        val amps = IntArray(steps.size * 2)
        steps.forEachIndexed { idx, s ->
            timings[idx * 2] = s.delayMs.toLong().coerceAtLeast(10L)
            amps[idx * 2] = 0
            timings[idx * 2 + 1] = 28L
            amps[idx * 2 + 1] = (s.scale * globalScale * 255).roundToInt().coerceIn(25, 255)
        }
        vibrateEffect(VibrationEffect.createWaveform(timings, amps, -1))
        emitImpulse(label, "COMP", 0.85f, timings.sum(), 140f, SoundSynth.ToneType.CLICK)
    }

    fun playBasicEnvelope(
        initialSharpness: Float,
        nodes: List<PwleNode>,
        label: String = "PWLE",
        shortCode: String = "PWLE",
        tone: SoundSynth.ToneType = SoundSynth.ToneType.RISE
    ) {
        if (nodes.isEmpty()) return
        val minDur = capabilities.envelopeMinDurationMs.coerceAtLeast(20L)
        if (Build.VERSION.SDK_INT >= 36 && capabilities.supportsEnvelope) {
            val built = runCatching {
                val builder = VibrationEffect.BasicEnvelopeBuilder()
                    .setInitialSharpness(initialSharpness.coerceIn(0f, 1f))
                val maxAllowed = (capabilities.envelopeMaxPoints - 1).coerceAtLeast(1)
                val trimmed = nodes.take(maxAllowed)
                trimmed.forEach { n ->
                    builder.addControlPoint(
                        (n.intensity * globalScale).coerceIn(0f, 1f),
                        n.sharpness.coerceIn(0f, 1f),
                        n.durationMs.coerceAtLeast(minDur)
                    )
                }
                // Android 16 BasicEnvelope requires final control point intensity == 0.0f
                if (trimmed.last().intensity > 0.001f) {
                    builder.addControlPoint(0f, trimmed.last().sharpness.coerceIn(0f, 1f), minDur)
                }
                builder.build()
            }.getOrNull()

            if (built != null) {
                vibrateEffect(built)
                val totalDur = nodes.sumOf { it.durationMs.coerceAtLeast(minDur) }
                val avgSharp = nodes.map { it.sharpness }.average().toFloat()
                emitImpulse(label, shortCode, nodes.maxOf { it.intensity }, totalDur, 60f + avgSharp * 180f, tone)
                return
            }
        }

        // Smooth Amplitude Waveform Fallback for pre-API 36 or non-PWLE devices
        val stepMs = 20L
        val timings = mutableListOf<Long>()
        val amps = mutableListOf<Int>()
        var prevI = 0f
        nodes.forEach { node ->
            val segSteps = (node.durationMs / stepMs).toInt().coerceAtLeast(1)
            for (s in 1..segSteps) {
                val frac = s.toFloat() / segSteps
                val cur = prevI + (node.intensity - prevI) * frac
                timings.add(stepMs)
                amps.add((cur * globalScale * 255).roundToInt().coerceIn(0, 255))
            }
            prevI = node.intensity
        }
        vibrateEffect(VibrationEffect.createWaveform(timings.toLongArray(), amps.toIntArray(), -1))
        emitImpulse(label, shortCode, nodes.maxOf { it.intensity }, timings.sum(), 130f, tone)
    }

    fun playFrequencyEnvelope(
        points: List<Triple<Float, Float, Long>>, // amplitude 0..1, freqHz, durationMs
        label: String = "FREQ",
        shortCode: String = "FREQ",
        tone: SoundSynth.ToneType = SoundSynth.ToneType.RISE
    ) {
        if (points.isEmpty()) return
        val minDur = capabilities.envelopeMinDurationMs.coerceAtLeast(20L)
        val minF = capabilities.minFrequencyHz
        val maxF = capabilities.maxFrequencyHz

        if (Build.VERSION.SDK_INT >= 36 && capabilities.supportsEnvelope) {
            val built = runCatching {
                val firstFreq = points.first().second.coerceIn(minF, maxF)
                val builder = VibrationEffect.WaveformEnvelopeBuilder()
                    .setInitialFrequencyHz(firstFreq)
                val maxAllowed = (capabilities.envelopeMaxPoints - 1).coerceAtLeast(1)
                val trimmed = points.take(maxAllowed)
                trimmed.forEach { (amp, freq, dur) ->
                    builder.addControlPoint(
                        (amp * globalScale).coerceIn(0f, 1f),
                        freq.coerceIn(minF, maxF),
                        dur.coerceAtLeast(minDur)
                    )
                }
                if (trimmed.last().first > 0.001f) {
                    builder.addControlPoint(0f, trimmed.last().second.coerceIn(minF, maxF), minDur)
                }
                builder.build()
            }.getOrNull()

            if (built != null) {
                vibrateEffect(built)
                val totalDur = points.sumOf { it.third.coerceAtLeast(minDur) }
                emitImpulse(label, shortCode, points.maxOf { it.first }, totalDur, points.last().second, tone)
                return
            }
        }
        // Fallback via BasicEnvelope or Waveform
        playBasicEnvelope(
            initialSharpness = 0.2f,
            nodes = points.map { (amp, freq, dur) ->
                val sharp = ((freq - minF) / (maxF - minF).coerceAtLeast(1f)).coerceIn(0f, 1f)
                PwleNode(amp, sharp, dur)
            },
            label = label,
            shortCode = shortCode,
            tone = tone
        )
    }

    fun playItem(item: HapticItem, scaleOverride: Float = 1.0f, hostView: View? = null) {
        val sc = (scaleOverride * globalScale).coerceIn(0.05f, 1.0f)
        when (item.category) {
            HapticCategory.PRIMITIVE -> {
                item.primitiveId?.let { playPrimitive(it, scaleOverride, item.nameFa) }
            }
            HapticCategory.PREDEFINED -> {
                val id = item.predefinedId ?: VibrationEffect.EFFECT_CLICK
                vibrateEffect(VibrationEffect.createPredefined(id))
                emitImpulse(item.nameFa, item.shortTag, sc, item.defaultDurationMs, item.freqHintHz, item.toneType)
            }
            HapticCategory.VIEW_CONSTANT -> {
                val c = item.viewConstant ?: HapticFeedbackConstants.KEYBOARD_TAP
                hostView?.performHapticFeedback(
                    c,
                    HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
                ) ?: vibrateEffect(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                emitImpulse(item.nameFa, item.shortTag, sc, item.defaultDurationMs, item.freqHintHz, item.toneType)
            }
            HapticCategory.PWLE_ENVELOPE -> playNamedPwle(item, scaleOverride)
            HapticCategory.COMPOSITION -> playNamedComposition(item, scaleOverride)
            HapticCategory.WAVEFORM -> playNamedWaveform(item, scaleOverride)
        }
    }

    private fun playNamedPwle(item: HapticItem, scale: Float) {
        val s = scale.coerceIn(0.1f, 1.0f)
        val minF = capabilities.minFrequencyHz
        val maxF = capabilities.maxFrequencyHz
        val resF = capabilities.resonantFrequencyHz.coerceIn(minF, maxF)
        when (item.id) {
            "pwle_purr" -> playBasicEnvelope(
                0.05f,
                listOf(
                    PwleNode(0.35f * s, 0.12f, 140),
                    PwleNode(0.65f * s, 0.22f, 180),
                    PwleNode(0.28f * s, 0.10f, 150),
                    PwleNode(0.60f * s, 0.20f, 180),
                    PwleNode(0.0f, 0.05f, 140)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.SPIN
            )
            "pwle_rocket" -> playFrequencyEnvelope(
                listOf(
                    Triple(0.25f * s, minF, 120),
                    Triple(0.55f * s, minF + (resF - minF) * 0.5f, 180),
                    Triple(0.85f * s, resF, 220),
                    Triple(1.0f * s, maxF, 260),
                    Triple(0.0f, maxF * 0.85f, 140)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.RISE
            )
            "pwle_spring" -> playBasicEnvelope(
                0.1f,
                listOf(
                    PwleNode(1.0f * s, 0.85f, 25),
                    PwleNode(0.15f * s, 0.30f, 95),
                    PwleNode(0.75f * s, 0.70f, 25),
                    PwleNode(0.10f * s, 0.25f, 80),
                    PwleNode(0.45f * s, 0.55f, 25),
                    PwleNode(0.0f, 0.15f, 70)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.THUD
            )
            "pwle_subdrop" -> playFrequencyEnvelope(
                listOf(
                    Triple(0.95f * s, (resF * 1.15f).coerceAtMost(maxF), 45),
                    Triple(1.0f * s, resF * 0.75f, 120),
                    Triple(0.85f * s, minF, 220),
                    Triple(0.0f, minF, 120)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.THUD
            )
            "pwle_heartbeat" -> playBasicEnvelope(
                0.05f,
                listOf(
                    PwleNode(0.95f * s, 0.20f, 45),
                    PwleNode(0.05f, 0.10f, 75),
                    PwleNode(0.65f * s, 0.15f, 40),
                    PwleNode(0.0f, 0.05f, 140)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.THUD
            )
            "pwle_tide" -> playBasicEnvelope(
                0.15f,
                listOf(
                    PwleNode(0.55f * s, 0.35f, 320),
                    PwleNode(0.85f * s, 0.55f, 280),
                    PwleNode(0.40f * s, 0.25f, 300),
                    PwleNode(0.0f, 0.10f, 260)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.RISE
            )
            "pwle_glass" -> playBasicEnvelope(
                0.95f,
                listOf(
                    PwleNode(1.0f * s, 1.0f, 22),
                    PwleNode(0.35f * s, 0.90f, 35),
                    PwleNode(0.75f * s, 0.95f, 22),
                    PwleNode(0.25f * s, 0.85f, 30),
                    PwleNode(0.0f, 0.70f, 50)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.TICK
            )
            "pwle_warp" -> playFrequencyEnvelope(
                listOf(
                    Triple(0.2f * s, minF, 80),
                    Triple(0.9f * s, maxF, 240),
                    Triple(1.0f * s, maxF, 80),
                    Triple(0.3f * s, minF, 90),
                    Triple(0.0f, minF, 40)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.RISE
            )
            "pwle_magnet" -> playBasicEnvelope(
                0.2f,
                listOf(
                    PwleNode(0.35f * s, 0.30f, 90),
                    PwleNode(1.0f * s, 0.95f, 22),
                    PwleNode(0.0f, 0.60f, 35)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.CLICK
            )
            "pwle_seismic" -> playFrequencyEnvelope(
                listOf(
                    Triple(0.5f * s, minF, 120),
                    Triple(0.95f * s, minF + 18f, 160),
                    Triple(0.70f * s, minF + 8f, 140),
                    Triple(1.0f * s, minF + 24f, 180),
                    Triple(0.0f, minF, 150)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.THUD
            )
            "pwle_engine" -> playFrequencyEnvelope(
                listOf(
                    Triple(0.4f * s, minF + 15f, 100),
                    Triple(0.85f * s, resF, 160),
                    Triple(0.45f * s, minF + 25f, 90),
                    Triple(1.0f * s, maxF * 0.9f, 200),
                    Triple(0.0f, minF + 10f, 160)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.RISE
            )
            "pwle_rain" -> playBasicEnvelope(
                0.65f,
                listOf(
                    PwleNode(0.45f * s, 0.80f, 22),
                    PwleNode(0.0f, 0.50f, 55),
                    PwleNode(0.30f * s, 0.70f, 22),
                    PwleNode(0.0f, 0.50f, 70),
                    PwleNode(0.55f * s, 0.90f, 22),
                    PwleNode(0.0f, 0.40f, 50)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.TICK
            )
            "pwle_arc" -> playBasicEnvelope(
                1.0f,
                listOf(
                    PwleNode(0.95f * s, 1.0f, 22),
                    PwleNode(0.20f * s, 0.95f, 24),
                    PwleNode(1.0f * s, 1.0f, 22),
                    PwleNode(0.15f * s, 0.90f, 24),
                    PwleNode(0.85f * s, 1.0f, 22),
                    PwleNode(0.0f, 0.80f, 30)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.TICK
            )
            else -> playFrequencyEnvelope( // Full Frequency Sweep
                listOf(
                    Triple(0.75f * s, minF, 60),
                    Triple(0.90f * s, resF, 260),
                    Triple(0.85f * s, maxF, 260),
                    Triple(0.75f * s, minF, 260),
                    Triple(0.0f, minF, 60)
                ),
                item.nameFa, item.shortTag, SoundSynth.ToneType.RISE
            )
        }
    }

    private fun playNamedComposition(item: HapticItem, scale: Float) {
        val P = VibrationEffect.Composition::class.java
        val CLICK = VibrationEffect.Composition.PRIMITIVE_CLICK
        val THUD = VibrationEffect.Composition.PRIMITIVE_THUD
        val SPIN = VibrationEffect.Composition.PRIMITIVE_SPIN
        val QRISE = VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
        val SRISE = VibrationEffect.Composition.PRIMITIVE_SLOW_RISE
        val QFALL = VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
        val TICK = VibrationEffect.Composition.PRIMITIVE_TICK
        val LTICK = VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        val s = scale.coerceIn(0.15f, 1.0f)

        val steps = when (item.id) {
            "comp_safe" -> listOf(
                ComposerStep(LTICK, 0.45f * s, 0),
                ComposerStep(LTICK, 0.55f * s, 65),
                ComposerStep(LTICK, 0.70f * s, 65),
                ComposerStep(THUD, 1.0f * s, 90),
                ComposerStep(QRISE, 0.85f * s, 40),
                ComposerStep(CLICK, 1.0f * s, 30)
            )
            "comp_cherry" -> listOf(
                ComposerStep(TICK, 0.75f * s, 0),
                ComposerStep(CLICK, 0.95f * s, 14)
            )
            "comp_lever" -> listOf(
                ComposerStep(QRISE, 0.75f * s, 0),
                ComposerStep(THUD, 1.0f * s, 20)
            )
            "comp_zipper" -> (0..7).map { i ->
                ComposerStep(TICK, (0.35f + i * 0.08f).coerceAtMost(1f) * s, if (i == 0) 0 else 28)
            }
            "comp_shotgun" -> listOf(
                ComposerStep(LTICK, 0.8f * s, 0),
                ComposerStep(CLICK, 0.9f * s, 55),
                ComposerStep(QRISE, 1.0f * s, 110),
                ComposerStep(THUD, 1.0f * s, 15),
                ComposerStep(QFALL, 0.85f * s, 25)
            )
            "comp_pinball" -> listOf(
                ComposerStep(THUD, 0.9f * s, 0),
                ComposerStep(CLICK, 1.0f * s, 45),
                ComposerStep(SPIN, 0.7f * s, 30),
                ComposerStep(CLICK, 0.85f * s, 50)
            )
            "comp_bow" -> listOf(
                ComposerStep(SRISE, 0.9f * s, 0),
                ComposerStep(LTICK, 0.6f * s, 30),
                ComposerStep(QFALL, 1.0f * s, 70),
                ComposerStep(TICK, 0.9f * s, 15)
            )
            "comp_drop" -> listOf(
                ComposerStep(QFALL, 0.65f * s, 0),
                ComposerStep(LTICK, 0.9f * s, 25),
                ComposerStep(TICK, 0.35f * s, 55)
            )
            "comp_coin" -> listOf(
                ComposerStep(QRISE, 0.6f * s, 0),
                ComposerStep(SPIN, 0.75f * s, 30),
                ComposerStep(TICK, 0.6f * s, 45),
                ComposerStep(TICK, 0.5f * s, 35),
                ComposerStep(CLICK, 0.9f * s, 30)
            )
            "comp_geiger" -> listOf(
                ComposerStep(TICK, 0.9f * s, 0),
                ComposerStep(TICK, 0.6f * s, 22),
                ComposerStep(TICK, 1.0f * s, 18),
                ComposerStep(TICK, 0.45f * s, 52),
                ComposerStep(TICK, 0.85f * s, 16),
                ComposerStep(TICK, 0.95f * s, 24)
            )
            "comp_sonar" -> listOf(
                ComposerStep(LTICK, 0.9f * s, 0),
                ComposerStep(SRISE, 0.55f * s, 35),
                ComposerStep(LTICK, 0.35f * s, 180)
            )
            "comp_drumroll" -> listOf(
                ComposerStep(LTICK, 0.4f * s, 0),
                ComposerStep(LTICK, 0.5f * s, 75),
                ComposerStep(LTICK, 0.65f * s, 60),
                ComposerStep(LTICK, 0.8f * s, 45),
                ComposerStep(LTICK, 0.9f * s, 35),
                ComposerStep(THUD, 1.0f * s, 30),
                ComposerStep(SPIN, 0.9f * s, 15)
            )
            "comp_vault" -> listOf(
                ComposerStep(SRISE, 0.8f * s, 0),
                ComposerStep(THUD, 1.0f * s, 20),
                ComposerStep(THUD, 0.65f * s, 90)
            )
            "comp_shutter" -> listOf(
                ComposerStep(TICK, 0.7f * s, 0),
                ComposerStep(CLICK, 1.0f * s, 18),
                ComposerStep(LTICK, 0.55f * s, 32)
            )
            "comp_espresso" -> listOf(
                ComposerStep(SPIN, 0.65f * s, 0),
                ComposerStep(SPIN, 0.85f * s, 20),
                ComposerStep(SPIN, 0.95f * s, 20),
                ComposerStep(QFALL, 0.75f * s, 25)
            )
            else -> listOf( // Gravity Bounce
                ComposerStep(THUD, 1.0f * s, 0),
                ComposerStep(THUD, 0.72f * s, 160),
                ComposerStep(THUD, 0.48f * s, 115),
                ComposerStep(LTICK, 0.35f * s, 80),
                ComposerStep(TICK, 0.25f * s, 50)
            )
        }
        playCustomComposition(steps, item.nameFa)
    }

    private fun playNamedWaveform(item: HapticItem, scale: Float) {
        val s = (scale * globalScale).coerceIn(0.15f, 1.0f)
        fun a(v: Int) = (v * s).roundToInt().coerceIn(0, 255)
        val (timings, amps) = when (item.id) {
            "wave_sine" -> {
                val n = 24
                val t = LongArray(n) { 25L }
                val am = IntArray(n) { i ->
                    val v = sin(PI * i / (n - 1)).toFloat()
                    a((v * 255).roundToInt())
                }
                t to am
            }
            "wave_knock" -> longArrayOf(0, 35, 85, 35, 85, 45) to intArrayOf(0, a(210), 0, a(230), 0, a(255))
            "wave_sos" -> longArrayOf(
                0, 70, 50, 70, 50, 70, 120,
                180, 60, 180, 60, 180, 120,
                70, 50, 70, 50, 70
            ) to intArrayOf(
                0, a(220), 0, a(220), 0, a(220), 0,
                a(255), 0, a(255), 0, a(255), 0,
                a(220), 0, a(220), 0, a(220)
            )
            "wave_siren" -> longArrayOf(
                30, 30, 30, 30, 30, 30, 30, 30,
                30, 30, 30, 30, 30, 30, 30, 30
            ) to intArrayOf(
                a(50), a(110), a(170), a(230), a(255), a(200), a(140), a(80),
                a(50), a(110), a(170), a(230), a(255), a(200), a(140), a(40)
            )
            "wave_breath" -> {
                val t = LongArray(30) { 35L }
                val am = IntArray(30) { i ->
                    val v = if (i < 15) i / 14f else (29 - i) / 14f
                    a((v * 210).roundToInt())
                }
                t to am
            }
            else -> longArrayOf(0, 50, 70, 35, 220, 50, 70, 35) to
                    intArrayOf(0, a(240), 0, a(150), 0, a(240), 0, a(150))
        }
        vibrateEffect(VibrationEffect.createWaveform(timings, amps, -1))
        emitImpulse(item.nameFa, item.shortTag, s, timings.sum(), item.freqHintHz, item.toneType)
    }

    private fun buildCompleteCatalog(): List<HapticItem> {
        val list = mutableListOf<HapticItem>()

        // 1. ALL 8 Hardware Primitives (LRA Native)
        list += listOf(
            HapticItem("prim_thud", "ضربه عمیق (THUD)", "PRIMITIVE_THUD", "ضربه سنگین، بم و توپر با فرکانس پایین و ترمز آنی موتور LRA", HapticCategory.PRIMITIVE, "THUD", 4, 90, 70f, SoundSynth.ToneType.THUD, primitiveId = VibrationEffect.Composition.PRIMITIVE_THUD),
            HapticItem("prim_click", "کلیک تیز مکانیکی (CLICK)", "PRIMITIVE_CLICK", "کلیک خشک، دقیق و لحظه‌ای مشابه کلید فلزی واقعی", HapticCategory.PRIMITIVE, "CLICK", 3, 40, 180f, SoundSynth.ToneType.CLICK, primitiveId = VibrationEffect.Composition.PRIMITIVE_CLICK),
            HapticItem("prim_spin", "چرخش بافت‌دار (SPIN)", "PRIMITIVE_SPIN", "حس چرخش چرخ‌دنده یا اسپینر فلزی در کف دست", HapticCategory.PRIMITIVE, "SPIN", 3, 140, 115f, SoundSynth.ToneType.SPIN, primitiveId = VibrationEffect.Composition.PRIMITIVE_SPIN),
            HapticItem("prim_qrise", "اوج‌گیری سریع (QUICK RISE)", "PRIMITIVE_QUICK_RISE", "افزایش ناگهانی انرژی و فرکانس مانند کشیدن ضامن یا پرش", HapticCategory.PRIMITIVE, "QRISE", 4, 110, 195f, SoundSynth.ToneType.RISE, primitiveId = VibrationEffect.Composition.PRIMITIVE_QUICK_RISE),
            HapticItem("prim_srise", "شارژ پیوسته (SLOW RISE)", "PRIMITIVE_SLOW_RISE", "بالا رفتن نرم و پیوسته لرزش مانند شارژ شدن اسلحه انرژی", HapticCategory.PRIMITIVE, "SRISE", 3, 210, 165f, SoundSynth.ToneType.RISE, primitiveId = VibrationEffect.Composition.PRIMITIVE_SLOW_RISE),
            HapticItem("prim_qfall", "سقوط ناگهانی (QUICK FALL)", "PRIMITIVE_QUICK_FALL", "افت سریع شدت و فرکانس مانند رها شدن یا خاموش شدن موتور", HapticCategory.PRIMITIVE, "QFALL", 3, 100, 85f, SoundSynth.ToneType.FALL, primitiveId = VibrationEffect.Composition.PRIMITIVE_QUICK_FALL),
            HapticItem("prim_tick", "تیک شیشه‌ای (TICK)", "PRIMITIVE_TICK", "ضربه فوق‌العاده ظریف، تیز و دقیق شبیه تیک‌تاک ساعت سوئیسی", HapticCategory.PRIMITIVE, "TICK", 1, 20, 235f, SoundSynth.ToneType.TICK, primitiveId = VibrationEffect.Composition.PRIMITIVE_TICK),
            HapticItem("prim_ltick", "تیک بم و چرب (LOW TICK)", "PRIMITIVE_LOW_TICK", "تیک نرم‌تر و عمیق‌تر برای چرخاندن ولوم و اسکرول مغناطیسی", HapticCategory.PRIMITIVE, "LTICK", 2, 35, 125f, SoundSynth.ToneType.TICK, primitiveId = VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
        )

        // 2. Android 16 PWLE Envelope Effects (14 rich curves)
        list += listOf(
            HapticItem("pwle_purr", "خرخر گربه (Cat Purr)", "BasicEnvelopeBuilder • PWLE", "موج پیوسته کم‌فرکانس و گرم شبیه خرخر آرام گربه روی دست", HapticCategory.PWLE_ENVELOPE, "PURR", 2, 790, 75f, SoundSynth.ToneType.SPIN),
            HapticItem("pwle_rocket", "پرتاب موشک (Rocket Launch)", "WaveformEnvelopeBuilder • Hz", "صعود پیوسته از پایین‌ترین تا بالاترین فرکانس موتور پیکسل", HapticCategory.PWLE_ENVELOPE, "RCKT", 4, 920, 210f, SoundSynth.ToneType.RISE),
            HapticItem("pwle_spring", "فنر جهنده (Bouncing Spring)", "BasicEnvelopeBuilder • Physics", "میرایی فیزیکی چندمرحله‌ای با کاهش ارتفاع و تیزی در هر جهش", HapticCategory.PWLE_ENVELOPE, "SPRG", 3, 320, 140f, SoundSynth.ToneType.THUD),
            HapticItem("pwle_subdrop", "دراپ ساب‌بیس (Sub-Bass Drop)", "WaveformEnvelopeBuilder • Low Hz", "افت فرکانسی عمیق از رزونانس به کف باند فرکانسی موتور", HapticCategory.PWLE_ENVELOPE, "DROP", 4, 505, 65f, SoundSynth.ToneType.THUD),
            HapticItem("pwle_heartbeat", "تپش قلب واقعی (Lub-Dub)", "BasicEnvelopeBuilder • Bio", "ضربه دوگانه طبیعی قلب با منحنی نرم و بدون تیزی مصنوعی", HapticCategory.PWLE_ENVELOPE, "BEAT", 3, 300, 80f, SoundSynth.ToneType.THUD),
            HapticItem("pwle_tide", "موج تنفس اقیانوس (Tide)", "BasicEnvelopeBuilder • Calm", "افزایش و کاهش آرام و پیوسته برای مدیتیشن و تمرکز", HapticCategory.PWLE_ENVELOPE, "TIDE", 2, 1160, 110f, SoundSynth.ToneType.RISE),
            HapticItem("pwle_glass", "شکستن شیشه (Glass Shatter)", "BasicEnvelopeBuilder • Sharp 1.0", "پالس‌های با حداکثر تیزی (Sharpness 1.0) و ریزش سریع", HapticCategory.PWLE_ENVELOPE, "GLSS", 4, 159, 240f, SoundSynth.ToneType.TICK),
            HapticItem("pwle_warp", "موتور فضاپیما (Warp Drive)", "WaveformEnvelopeBuilder • Sweep", "شتاب سریع تا سقف هرتز و افت ناگهانی هنگام ورود به هایپراسپیس", HapticCategory.PWLE_ENVELOPE, "WARP", 4, 530, 220f, SoundSynth.ToneType.RISE),
            HapticItem("pwle_magnet", "چسبیدن آهنربا (Magnetic Snap)", "BasicEnvelopeBuilder • Snap", "کشش اولیه نرم و قفل شدن ناگهانی دو قطب آهنربای قوی", HapticCategory.PWLE_ENVELOPE, "MAGN", 3, 147, 170f, SoundSynth.ToneType.CLICK),
            HapticItem("pwle_seismic", "لرزش زمین‌لرزه (Seismic)", "WaveformEnvelopeBuilder • Rumble", "راندمان پیوسته در فرکانس‌های زیرین با نوسان غیرخطی", HapticCategory.PWLE_ENVELOPE, "QUAK", 4, 750, 68f, SoundSynth.ToneType.THUD),
            HapticItem("pwle_engine", "گاز دادن موتور اسپرت (Rev)", "WaveformEnvelopeBuilder • Dual", "دو پالس پی‌درپی بالا رفتن دور موتور با تغییر فرکانس واقعی", HapticCategory.PWLE_ENVELOPE, "REV", 4, 710, 185f, SoundSynth.ToneType.RISE),
            HapticItem("pwle_rain", "قطرات باران (Raindrops)", "BasicEnvelopeBuilder • Micro", "قطرات پراکنده و تیز با شدت‌های متفاوت روی شیشه", HapticCategory.PWLE_ENVELOPE, "RAIN", 1, 241, 215f, SoundSynth.ToneType.TICK),
            HapticItem("pwle_arc", "جرقه الکتریکی (Electric Arc)", "BasicEnvelopeBuilder • Zap", "تخلیه الکتریکی بسیار سریع با قله‌های تیزی حداکثری", HapticCategory.PWLE_ENVELOPE, "ZAP", 4, 144, 245f, SoundSynth.ToneType.TICK),
            HapticItem("pwle_sweep", "جاروب کامل فرکانس (Hz Sweep)", "WaveformEnvelopeBuilder • Full", "تست کل طیف فرکانسی موتور از حداقل تا حداکثر هرتز و بازگشت", HapticCategory.PWLE_ENVELOPE, "SWP", 3, 900, 150f, SoundSynth.ToneType.RISE)
        )

        // 3. Multi-Primitive Compositions (16 physical simulations)
        list += listOf(
            HapticItem("comp_safe", "باز شدن قفل گاوصندوق", "Composition • 6 Primitives", "سه تیک چرخش ولوم + ضربه پین + باز شدن زبانه فولادی", HapticCategory.COMPOSITION, "SAFE", 4, 420, 120f, SoundSynth.ToneType.THUD),
            HapticItem("comp_cherry", "سوئیچ مکانیکی Cherry Blue", "Composition • TICK+CLICK", "لمس دو مرحله‌ای فنر و نقطه فعال‌سازی کیبورد مکانیکی", HapticCategory.COMPOSITION, "KEY", 3, 60, 195f, SoundSynth.ToneType.CLICK),
            HapticItem("comp_lever", "اهرم برق صنعتی سنگین", "Composition • QRISE+THUD", "مقاومت اولیه و کوبش محکم هنگام جا افتادن کلید", HapticCategory.COMPOSITION, "LEVR", 4, 140, 95f, SoundSynth.ToneType.THUD),
            HapticItem("comp_zipper", "کشیدن زیپ فلزی", "Composition • 8x TICK", "هشت دندانه پی‌درپی با شدت افزایشی سریع", HapticCategory.COMPOSITION, "ZIP", 2, 240, 225f, SoundSynth.ToneType.TICK),
            HapticItem("comp_shotgun", "مسلح کردن و شلیک شاتگان", "Composition • 5 Primitives", "صدای پمپ دو مرحله‌ای + لگد سنگین THUD و تخلیه", HapticCategory.COMPOSITION, "SHOT", 4, 340, 80f, SoundSynth.ToneType.THUD),
            HapticItem("comp_pinball", "برخورد بامپر پین‌بال", "Composition • THUD+SPIN", "ضربه توپ فلزی و چرخش سریع بامپر الکترومغناطیسی", HapticCategory.COMPOSITION, "PINB", 3, 210, 145f, SoundSynth.ToneType.CLICK),
            HapticItem("comp_bow", "کشیدن و رها کردن کمان", "Composition • SRISE+QFALL", "تنش تدریجی زه کمان و رهایی ناگهانی تیر", HapticCategory.COMPOSITION, "BOW", 4, 360, 160f, SoundSynth.ToneType.RISE),
            HapticItem("comp_drop", "افتادن قطره آب", "Composition • QFALL+LTICK", "سقوط لطیف و موجک ثانویه برخورد به سطح آب", HapticCategory.COMPOSITION, "DRP", 2, 130, 135f, SoundSynth.ToneType.FALL),
            HapticItem("comp_coin", "شیر یا خط سکه فلزی", "Composition • SPIN+CLICK", "پرتاب، چرخش در هوا و نشستن سکه روی میز", HapticCategory.COMPOSITION, "COIN", 2, 220, 175f, SoundSynth.ToneType.SPIN),
            HapticItem("comp_geiger", "شمارنده گایگر رادیواکتیو", "Composition • 6x Micro TICK", "تیک‌های نامنظم و تند شبیه سنسور تشعشع", HapticCategory.COMPOSITION, "GEIG", 2, 190, 240f, SoundSynth.ToneType.TICK),
            HapticItem("comp_sonar", "پینگ سونار زیردریایی", "Composition • LTICK+SRISE", "پالس اولیه و پژواک نرم بازگشتی در عمق آب", HapticCategory.COMPOSITION, "PING", 2, 340, 110f, SoundSynth.ToneType.CHIME),
            HapticItem("comp_drumroll", "درام‌رول تا ضربه نهایی", "Composition • 7 Primitives", "ضربات شتاب‌گیرنده طبل و پایان با ضربه کوبنده", HapticCategory.COMPOSITION, "DRUM", 4, 390, 100f, SoundSynth.ToneType.THUD),
            HapticItem("comp_vault", "بسته شدن درِ گاوصندوق بانکی", "Composition • SRISE+2xTHUD", "حرکت سنگین درِ فلزی و دو ضربه قفل شدن نهایی", HapticCategory.COMPOSITION, "VALT", 4, 290, 72f, SoundSynth.ToneType.THUD),
            HapticItem("comp_shutter", "شاتر مکانیکی دوربین DSLR", "Composition • 3 Primitives", "بالا رفتن آینه، باز شدن پرده شاتر و بازگشت", HapticCategory.COMPOSITION, "CAM", 3, 95, 190f, SoundSynth.ToneType.CLICK),
            HapticItem("comp_espresso", "بخار دستگاه اسپرسوساز", "Composition • 3xSPIN+QFALL", "لرزش ممتد و پرفشار بخار و قطع ناگهانی شیر", HapticCategory.COMPOSITION, "ESPR", 3, 280, 120f, SoundSynth.ToneType.SPIN),
            HapticItem("comp_bounce", "برخورد توپ فلزی روی زمین", "Composition • Gravity Decay", "پنج برخورد متوالی با کاهش واقعی زمان و شدت ضربه", HapticCategory.COMPOSITION, "BNCE", 3, 470, 95f, SoundSynth.ToneType.THUD)
        )

        // 4. All 4 Predefined OS Effects
        list += listOf(
            HapticItem("pre_click", "کلیک رسمی اندروید", "EFFECT_CLICK", "افکت استاندارد کلیک بهینه‌شده توسط کارخانه سازنده", HapticCategory.PREDEFINED, "ECLK", 2, 35, 175f, SoundSynth.ToneType.CLICK, predefinedId = VibrationEffect.EFFECT_CLICK),
            HapticItem("pre_dclick", "دابل‌کلیک رسمی اندروید", "EFFECT_DOUBLE_CLICK", "دو ضربه سریع و متوالی برای تایید یا تغییر وضعیت", HapticCategory.PREDEFINED, "DCLK", 3, 85, 175f, SoundSynth.ToneType.CLICK, predefinedId = VibrationEffect.EFFECT_DOUBLE_CLICK),
            HapticItem("pre_hclick", "کلیک سنگین رسمی", "EFFECT_HEAVY_CLICK", "ضربه پرقدرت‌تر برای اکشن‌های مهم سیستمی", HapticCategory.PREDEFINED, "HCLK", 4, 55, 110f, SoundSynth.ToneType.THUD, predefinedId = VibrationEffect.EFFECT_HEAVY_CLICK),
            HapticItem("pre_tick", "تیک سبک رسمی", "EFFECT_TICK", "سبک‌ترین افکت استاندارد برای تعامل‌های ظریف", HapticCategory.PREDEFINED, "ETCK", 1, 20, 220f, SoundSynth.ToneType.TICK, predefinedId = VibrationEffect.EFFECT_TICK)
        )

        // 5. Amplitude Waveforms (6 patterns)
        list += listOf(
            HapticItem("wave_sine", "موج سینوسی نرم (Sine Fade)", "Waveform • 24-Step Amp", "افزایش و کاهش کاملاً پیوسته دامنه از ۰ تا ۲۵۵", HapticCategory.WAVEFORM, "SINE", 3, 600, 145f, SoundSynth.ToneType.RISE),
            HapticItem("wave_knock", "سه ضربه در زدن (Triple Knock)", "Waveform • Rising Amp", "سه تقه پشت سر هم با شدت صعودی", HapticCategory.WAVEFORM, "KNCK", 3, 285, 125f, SoundSynth.ToneType.THUD),
            HapticItem("wave_sos", "کد مورس S-O-S", "Waveform • Morse", "سه کوتاه، سه بلند، سه کوتاه استاندارد مورس", HapticCategory.WAVEFORM, "SOS", 4, 1500, 160f, SoundSynth.ToneType.CLICK),
            HapticItem("wave_siren", "موج آژیر دوقلو (Siren)", "Waveform • Dual Ramp", "دو قله متوالی دامنه برای هشدار حسی فوری", HapticCategory.WAVEFORM, "SIRN", 4, 480, 185f, SoundSynth.ToneType.RISE),
            HapticItem("wave_breath", "ریتم تنفس نرم", "Waveform • 30-Step", "موج خطی آرام برای هماهنگی دم و بازدم", HapticCategory.WAVEFORM, "BRTH", 2, 1050, 110f, SoundSynth.ToneType.RISE),
            HapticItem("wave_ecg", "مانیتور ضربان قلب (ECG)", "Waveform • Double Beat", "دو چرخه کامل تپش قلب با کنترل دقیق دامنه", HapticCategory.WAVEFORM, "ECG", 3, 530, 90f, SoundSynth.ToneType.THUD)
        )

        // 6. ALL 20 Android View HapticFeedbackConstants
        val viewConstants = mutableListOf(
            Triple("vc_long_press", "فشار طولانی (LONG_PRESS)", HapticFeedbackConstants.LONG_PRESS),
            Triple("vc_virtual_key", "کلید مجازی (VIRTUAL_KEY)", HapticFeedbackConstants.VIRTUAL_KEY),
            Triple("vc_keyboard_tap", "تایپ کیبورد (KEYBOARD_TAP)", HapticFeedbackConstants.KEYBOARD_TAP),
            Triple("vc_clock_tick", "تیک ساعت (CLOCK_TICK)", HapticFeedbackConstants.CLOCK_TICK),
            Triple("vc_context_click", "کلیک منو (CONTEXT_CLICK)", HapticFeedbackConstants.CONTEXT_CLICK),
            Triple("vc_kb_press", "فشار کلید (KEYBOARD_PRESS)", HapticFeedbackConstants.KEYBOARD_PRESS),
            Triple("vc_kb_release", "رها کردن کلید (KEYBOARD_RELEASE)", HapticFeedbackConstants.KEYBOARD_RELEASE),
            Triple("vc_vk_release", "رها کردن مجازی (VIRTUAL_KEY_RELEASE)", HapticFeedbackConstants.VIRTUAL_KEY_RELEASE),
            Triple("vc_text_handle", "جابجایی نشانگر متن (TEXT_HANDLE_MOVE)", HapticFeedbackConstants.TEXT_HANDLE_MOVE)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            viewConstants += listOf(
                Triple("vc_gesture_start", "شروع ژست حرکتی (GESTURE_START)", HapticFeedbackConstants.GESTURE_START),
                Triple("vc_gesture_end", "پایان ژست حرکتی (GESTURE_END)", HapticFeedbackConstants.GESTURE_END),
                Triple("vc_confirm", "تأیید موفقیت (CONFIRM)", HapticFeedbackConstants.CONFIRM),
                Triple("vc_reject", "رد / خطا (REJECT)", HapticFeedbackConstants.REJECT)
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            viewConstants += listOf(
                Triple("vc_toggle_on", "روشن شدن سوییچ (TOGGLE_ON)", HapticFeedbackConstants.TOGGLE_ON),
                Triple("vc_toggle_off", "خاموش شدن سوییچ (TOGGLE_OFF)", HapticFeedbackConstants.TOGGLE_OFF),
                Triple("vc_thresh_act", "عبور از آستانه فعال (THRESHOLD_ACTIVATE)", HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE),
                Triple("vc_thresh_deact", "عبور از آستانه غیرفعال (THRESHOLD_DEACTIVATE)", HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE),
                Triple("vc_drag_start", "شروع کشیدن (DRAG_START)", HapticFeedbackConstants.DRAG_START),
                Triple("vc_seg_tick", "تیک بخش‌بندی اسلایدر (SEGMENT_TICK)", HapticFeedbackConstants.SEGMENT_TICK),
                Triple("vc_seg_freq", "تیک سریع اسلایدر (SEGMENT_FREQUENT_TICK)", HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
            )
        }

        viewConstants.forEach { (id, fa, code) ->
            list += HapticItem(
                id = id,
                nameFa = fa,
                techName = "HapticFeedbackConstants",
                descriptionFa = "ثابت استاندارد لایه View سیستم‌عامل اندروید برای بازخورد لمسی یکپارچه",
                category = HapticCategory.VIEW_CONSTANT,
                shortTag = "UI",
                strengthBars = 2,
                defaultDurationMs = 30,
                freqHintHz = 165f,
                toneType = SoundSynth.ToneType.TICK,
                viewConstant = code
            )
        }

        return list
    }
}
