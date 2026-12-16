package com.tactilex.haptics.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.tactilex.haptics.MainActivity
import com.tactilex.haptics.R
import com.tactilex.haptics.engine.HapticEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class LiveSessionMode(
    val id: String,
    val titleFa: String,
    val subtitleFa: String,
    val badge: String
) {
    BOX_BREATHING("box", "تنفس جعبه‌ای ۴-۴-۴-۴", "دم ← حبس ← بازدم ← مکث با هپتیک ریتمیک روی AOD", "BREATH"),
    FOCUS_FLOW("focus", "فوکوس لمسی (پومودورو)", "نوار پیشرفت چندبخشی روی AOD با نبض دقیقه‌ای", "FOCUS"),
    HEARTBEAT("heart", "نبض آرام‌بخش ۶۰ BPM", "تپش قلب واقعی Lub-Dub روی دست و قفل صفحه", "60 BPM"),
    METRONOME("metro", "مترونوم هپتیکی زنده", "ریتم دقیق ۴/۴ لمسی با کنترل مستقیم از قفل صفحه", "90 BPM")
}

data class LiveSessionState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val mode: LiveSessionMode = LiveSessionMode.BOX_BREATHING,
    val progress: Int = 0, // 0..100
    val phaseTitle: String = "آماده شروع",
    val chipText: String = "آماده",
    val cycleCount: Int = 0,
    val isPromotedCapable: Boolean = false
)

class HapticLiveService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var engine: HapticEngine
    private var tickJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        engine = HapticEngine(applicationContext)
        createChannel()
        updatePromotedStatus(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val modeId = intent.getStringExtra(EXTRA_MODE) ?: LiveSessionMode.BOX_BREATHING.id
                val mode = LiveSessionMode.entries.find { it.id == modeId } ?: LiveSessionMode.BOX_BREATHING
                startLiveSession(mode)
            }
            ACTION_TOGGLE_PAUSE -> {
                val cur = _state.value
                if (cur.isRunning) {
                    _state.value = cur.copy(
                        isPaused = !cur.isPaused,
                        chipText = if (!cur.isPaused) "مکث" else cur.chipText
                    )
                    postLiveNotification(_state.value)
                }
            }
            ACTION_MANUAL_PULSE -> {
                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, "AOD Pulse")
            }
            ACTION_STOP -> {
                stopLiveSession()
            }
        }
        return START_STICKY
    }

    private fun startLiveSession(mode: LiveSessionMode) {
        tickJob?.cancel()
        val initialState = LiveSessionState(
            isRunning = true,
            isPaused = false,
            mode = mode,
            progress = 2,
            phaseTitle = mode.titleFa,
            chipText = mode.badge,
            cycleCount = 1,
            isPromotedCapable = canPostPromoted(applicationContext)
        )
        _state.value = initialState

        val notif = buildLiveNotification(initialState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }

        tickJob = serviceScope.launch {
            var tick = 0
            while (isActive) {
                if (!_state.value.isPaused) {
                    val next = stepSession(mode, tick)
                    _state.value = next
                    postLiveNotification(next)
                    tick++
                }
                delay(
                    when (mode) {
                        LiveSessionMode.HEARTBEAT -> 1000L
                        LiveSessionMode.METRONOME -> 666L
                        else -> 1000L
                    }
                )
            }
        }
    }

    private fun stepSession(mode: LiveSessionMode, tick: Int): LiveSessionState {
        val promoted = canPostPromoted(applicationContext)
        return when (mode) {
            LiveSessionMode.BOX_BREATHING -> {
                val secInCycle = tick % 16
                val cycle = (tick / 16) + 1
                val progress = ((secInCycle + 1) * 100) / 16
                val (phase, chip) = when (secInCycle) {
                    in 0..3 -> {
                        if (secInCycle == 0) engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, 0.85f, "دم")
                        else engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.35f, "دم")
                        "فاز ۱: دم عمیق (${4 - secInCycle} ثانیه)" to "دم ${4 - secInCycle}s"
                    }
                    in 4..7 -> {
                        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.55f, "حبس")
                        "فاز ۲: حبس نفس (${8 - secInCycle} ثانیه)" to "حبس ${8 - secInCycle}s"
                    }
                    in 8..11 -> {
                        if (secInCycle == 8) engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, 0.85f, "بازدم")
                        else engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.30f, "بازدم")
                        "فاز ۳: بازدم آرام (${12 - secInCycle} ثانیه)" to "باز ${12 - secInCycle}s"
                    }
                    else -> {
                        if (secInCycle == 12) engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.65f, "مکث")
                        "فاز ۴: آرامش و مکث (${16 - secInCycle} ثانیه)" to "مکث ${16 - secInCycle}s"
                    }
                }
                LiveSessionState(true, false, mode, progress, phase, chip, cycle, promoted)
            }

            LiveSessionMode.FOCUS_FLOW -> {
                val totalSeconds = 25 * 60
                val elapsed = tick % totalSeconds
                val remaining = totalSeconds - elapsed
                val mins = remaining / 60
                val secs = remaining % 60
                val progress = ((elapsed * 100) / totalSeconds).coerceIn(1, 100)
                if (elapsed % 60 == 0) {
                    engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.8f, "Minute Pulse")
                }
                val stage = when {
                    progress < 40 -> "مرحله ۱: ورود به تمرکز عمیق"
                    progress < 80 -> "مرحله ۲: اوج جریان ذهنی"
                    else -> "مرحله ۳: جمع‌بندی و استراحت نزدیک"
                }
                val chip = String.format("%02d:%02d", mins, secs)
                LiveSessionState(true, false, mode, progress, "$stage • باقی‌مانده $chip", chip, (tick / totalSeconds) + 1, promoted)
            }

            LiveSessionMode.HEARTBEAT -> {
                val step = tick % 60
                val progress = ((step + 1) * 100) / 60
                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.85f, "Lub")
                serviceScope.launch {
                    delay(175L)
                    if (_state.value.isRunning && !_state.value.isPaused) {
                        engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.55f, "Dub")
                    }
                }
                LiveSessionState(
                    true, false, mode, progress,
                    "ریتم آرام‌بخش تپش قلب • ضربان ${tick + 1}",
                    "60 BPM", (tick / 60) + 1, promoted
                )
            }

            LiveSessionMode.METRONOME -> {
                val beat = (tick % 4) + 1
                val progress = beat * 25
                if (beat == 1) {
                    engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, "Beat 1")
                } else {
                    engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.65f, "Beat $beat")
                }
                LiveSessionState(
                    true, false, mode, progress,
                    "مترونوم لمسی ۴/۴ • ضربه $beat از ۴",
                    "B$beat/4", (tick / 4) + 1, promoted
                )
            }
        }
    }

    private fun stopLiveSession() {
        tickJob?.cancel()
        engine.cancel()
        _state.value = LiveSessionState(
            isRunning = false,
            isPaused = false,
            mode = _state.value.mode,
            isPromotedCapable = canPostPromoted(applicationContext)
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun postLiveNotification(state: LiveSessionState) {
        runCatching {
            val nm = NotificationManagerCompat.from(this)
            nm.notify(NOTIFICATION_ID, buildLiveNotification(state))
        }
    }

    private fun buildLiveNotification(state: LiveSessionState): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = PendingIntent.getService(
            this, 1,
            Intent(this, HapticLiveService::class.java).apply { action = ACTION_TOGGLE_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pulseIntent = PendingIntent.getService(
            this, 2,
            Intent(this, HapticLiveService::class.java).apply { action = ACTION_MANUAL_PULSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this, 3,
            Intent(this, HapticLiveService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Android 16 ProgressStyle with expressive colored segments & milestone points for AOD / Lock Screen
        val segments = when (state.mode) {
            LiveSessionMode.BOX_BREATHING -> listOf(
                NotificationCompat.ProgressStyle.Segment(25).setColor(Color.parseColor("#38BDF8")), // Inhale Cyan
                NotificationCompat.ProgressStyle.Segment(25).setColor(Color.parseColor("#C6FF00")), // Hold Lime
                NotificationCompat.ProgressStyle.Segment(25).setColor(Color.parseColor("#A855F7")), // Exhale Violet
                NotificationCompat.ProgressStyle.Segment(25).setColor(Color.parseColor("#FB7185"))  // Rest Rose
            )
            LiveSessionMode.FOCUS_FLOW -> listOf(
                NotificationCompat.ProgressStyle.Segment(40).setColor(Color.parseColor("#C6FF00")),
                NotificationCompat.ProgressStyle.Segment(40).setColor(Color.parseColor("#38BDF8")),
                NotificationCompat.ProgressStyle.Segment(20).setColor(Color.parseColor("#F59E0B"))
            )
            LiveSessionMode.HEARTBEAT -> listOf(
                NotificationCompat.ProgressStyle.Segment(50).setColor(Color.parseColor("#FF2E5B")),
                NotificationCompat.ProgressStyle.Segment(50).setColor(Color.parseColor("#FB7185"))
            )
            LiveSessionMode.METRONOME -> listOf(
                NotificationCompat.ProgressStyle.Segment(25).setColor(Color.parseColor("#FF2E5B")),
                NotificationCompat.ProgressStyle.Segment(25).setColor(Color.parseColor("#C6FF00")),
                NotificationCompat.ProgressStyle.Segment(25).setColor(Color.parseColor("#38BDF8")),
                NotificationCompat.ProgressStyle.Segment(25).setColor(Color.parseColor("#A855F7"))
            )
        }

        val points = listOf(
            NotificationCompat.ProgressStyle.Point(25).setColor(Color.WHITE),
            NotificationCompat.ProgressStyle.Point(50).setColor(Color.WHITE),
            NotificationCompat.ProgressStyle.Point(75).setColor(Color.WHITE)
        )

        val progressStyle = NotificationCompat.ProgressStyle()
            .setStyledByProgress(false)
            .setProgressSegments(segments)
            .setProgressPoints(points)
            .setProgress(state.progress.coerceIn(0, 100))
            .setProgressTrackerIcon(IconCompat.createWithResource(this, R.drawable.ic_tracker_pulse))

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_haptic_notif)
            .setContentTitle("TactileX • ${state.mode.titleFa}")
            .setContentText(state.phaseTitle)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setRequestPromotedOngoing(true)
            .setShortCriticalText(state.chipText.take(6))
            .setStyle(progressStyle)
            .addAction(0, if (state.isPaused) "ادامه" else "مکث", pauseIntent)
            .addAction(0, "نبض THUD", pulseIntent)
            .addAction(0, "پایان", stopIntent)
            .build()
    }

    private fun createChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "TactileX Live Update (AOD)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "نمایش زنده جلسات هپتیکی روی صفحه قفل، نوار وضعیت و AOD"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        tickJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "tactilex_live_updates_v1"
        const val NOTIFICATION_ID = 1601
        const val ACTION_START = "com.tactilex.haptics.START_LIVE"
        const val ACTION_STOP = "com.tactilex.haptics.STOP_LIVE"
        const val ACTION_TOGGLE_PAUSE = "com.tactilex.haptics.TOGGLE_PAUSE"
        const val ACTION_MANUAL_PULSE = "com.tactilex.haptics.MANUAL_PULSE"
        const val EXTRA_MODE = "extra_mode"

        private val _state = MutableStateFlow(LiveSessionState())
        val state: StateFlow<LiveSessionState> = _state.asStateFlow()

        fun canPostPromoted(context: Context): Boolean {
            return runCatching {
                NotificationManagerCompat.from(context).canPostPromotedNotifications()
            }.getOrDefault(false)
        }

        fun updatePromotedStatus(context: Context) {
            _state.value = _state.value.copy(isPromotedCapable = canPostPromoted(context))
        }

        fun start(context: Context, mode: LiveSessionMode) {
            val intent = Intent(context, HapticLiveService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode.id)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, HapticLiveService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
