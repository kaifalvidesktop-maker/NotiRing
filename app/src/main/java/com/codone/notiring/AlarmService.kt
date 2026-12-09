package com.codone.notiring

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/** Foreground service: plays the alarm on the ALARM stream, vibrates, shows full-screen UI. */
class AlarmService : Service() {
    private var player: MediaPlayer? = null
    private var wake: PowerManager.WakeLock? = null
    private val h = Handler(Looper.getMainLooper())
    private var app = ""; private var title = ""; private var text = ""
    private var ruleName = ""; private var tone = ""; private var vib = true; private var volPct = 100; private var snoozeOverride = 0; private var vibPat = 0
    private var voiceMode = VOICE_OFF; private var leftMin = 0; private var speech = ""
    private var tts: TextToSpeech? = null; private var ttsReady = false
    private val speakAgain = Runnable { speakOnce() }
    private val autoStop = Runnable { shutdown() }
    private val resume = Runnable { startRinging() }
    private var vol = 1f
    private var oldVolume = -1
    private val rampStep = object : Runnable {
        override fun run() {
            vol = (vol + 0.1f).coerceAtMost(1f)
            player?.setVolume(vol, vol)
            if (vol < 1f) h.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> shutdown()
            ACTION_SNOOZE -> snooze()
            else -> {
                app = intent?.getStringExtra(X_APP).orEmpty()
                title = intent?.getStringExtra(X_TITLE).orEmpty()
                text = intent?.getStringExtra(X_TEXT).orEmpty()
                ruleName = intent?.getStringExtra(X_RULE).orEmpty()
                tone = intent?.getStringExtra(X_TONE).orEmpty()
                vib = intent?.getBooleanExtra(X_VIB, true) ?: true
                volPct = intent?.getIntExtra(X_VOL, 100) ?: 100
                snoozeOverride = intent?.getIntExtra(X_SNOOZE, 0) ?: 0
                vibPat = intent?.getIntExtra(X_VPAT, 0) ?: 0
                voiceMode = intent?.getIntExtra(X_VOICE, VOICE_OFF) ?: VOICE_OFF
                leftMin = intent?.getIntExtra(X_LEFT, 0) ?: 0
                speech = (if (text.isBlank()) "$title sent you a message" else "$title says $text").take(160)
                if (voiceMode != VOICE_OFF) initTts()
                _ringing.value = true
                goForeground(buildNotification(snoozed = false))
                startRinging()
            }
        }
        return START_NOT_STICKY
    }

    private fun goForeground(n: Notification) {
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(NOTIF_ID, n)
    }

    private fun startRinging() {
        _ringing.value = true
        stopSound()
        val pm = getSystemService(PowerManager::class.java)
        if (wake == null) wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "notiring:alarm").apply { acquire(10 * 60_000L) }

        val am = getSystemService(AudioManager::class.java)
        if (oldVolume < 0) oldVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        am.setStreamVolume(AudioManager.STREAM_ALARM, (maxVol * volPct / 100).coerceIn(1, maxVol), 0)

        val saved = tone.ifBlank { Store(this).ringtone }
        val uri: Uri = (if (saved.isNotBlank()) Uri.parse(saved) else null)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        if (voiceMode != VOICE_ONLY) try {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                setDataSource(this@AlarmService, uri)
                isLooping = true
                prepare(); start()
                if (voiceMode == VOICE_BOTH) setVolume(0.3f, 0.3f) // keep the voice audible over the tone
            }
        } catch (_: Exception) { /* fall back to vibration only */ }

        if (Store(this).ramp && voiceMode != VOICE_BOTH && player != null) { // gentle start: 10% → 100% over ~9 seconds
            vol = 0.1f
            player?.setVolume(vol, vol)
            h.postDelayed(rampStep, 1000)
        }

        if (vib) getSystemService(Vibrator::class.java)
            .vibrate(VibrationEffect.createWaveform(VIB_PATTERNS[vibPat.coerceIn(0, VIB_PATTERNS.lastIndex)], 0))
        if (voiceMode != VOICE_OFF) speakOnce()
        h.removeCallbacks(autoStop)
        h.postDelayed(autoStop, autoStopMs())
    }

    private fun snooze() {
        stopSound()
        h.removeCallbacks(autoStop)
        _ringing.value = false
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(snoozed = true))
        h.postDelayed(resume, (if (snoozeOverride > 0) snoozeOverride else Store(this).snoozeMin) * 60_000L)
    }

    private fun stopSound() {
        h.removeCallbacks(resume)
        h.removeCallbacks(rampStep)
        h.removeCallbacks(speakAgain)
        tts?.stop()
        try { player?.stop() } catch (_: Exception) {}
        player?.release(); player = null
        getSystemService(Vibrator::class.java).cancel()
    }

    private fun shutdown() {
        stopSound()
        h.removeCallbacks(autoStop)
        _ringing.value = false
        wake?.let { if (it.isHeld) it.release() }; wake = null
        if (oldVolume >= 0) {
            getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_ALARM, oldVolume, 0)
            oldVolume = -1
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopSound(); _ringing.value = false
        tts?.shutdown(); tts = null; ttsReady = false
        super.onDestroy()
    }

    /** Ring until the rule's time window ends (max 3 h); all-day rules stop after 10 minutes. */
    private fun autoStopMs(): Long = if (leftMin > 0) leftMin.coerceAtMost(180) * 60_000L else 10 * 60_000L

    private fun initTts() {
        if (tts != null) return
        tts = TextToSpeech(this) { status ->
            val t = tts
            if (status != TextToSpeech.SUCCESS || t == null) return@TextToSpeech
            val r = t.setLanguage(Locale.getDefault())
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) t.setLanguage(Locale.ENGLISH)
            t.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            )
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { h.postDelayed(speakAgain, 1500) } // repeat until stopped
                @Suppress("OVERRIDE_DEPRECATION")
                override fun onError(utteranceId: String?) { h.postDelayed(speakAgain, 3000) }
            })
            ttsReady = true
            h.post { speakOnce() }
        }
    }

    private fun speakOnce() {
        if (!ttsReady || !_ringing.value || voiceMode == VOICE_OFF) return
        tts?.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "noti")
    }

    private fun buildNotification(snoozed: Boolean): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(null, null); enableVibration(false)
                }
            )
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, AlarmActivity::class.java)
                .putExtra(X_APP, app).putExtra(X_TITLE, title).putExtra(X_TEXT, text).putExtra(X_RULE, ruleName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), flags
        )
        fun act(a: String, code: Int) = PendingIntent.getService(this, code, Intent(this, AlarmService::class.java).setAction(a), flags)

        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (snoozed) "Snoozed • $title" else "$app • $title")
            .setContentText(if (snoozed) "Will ring again soon" else text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setColor(0xFF8B5CF6.toInt())
            .setOngoing(true)
            .setContentIntent(open)
            .apply { if (!snoozed) setFullScreenIntent(open, true) }
            .addAction(0, "Stop", act(ACTION_STOP, 1))
            .apply { if (!snoozed) addAction(0, "Snooze", act(ACTION_SNOOZE, 2)) }
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.codone.notiring.STOP"
        const val ACTION_SNOOZE = "com.codone.notiring.SNOOZE"
        const val X_APP = "app"; const val X_TITLE = "title"; const val X_TEXT = "text"
        const val X_RULE = "rule"; const val X_TONE = "tone"; const val X_VIB = "vib"; const val X_VOL = "vol"; const val X_SNOOZE = "snz"; const val X_VPAT = "vpat"; const val X_VOICE = "voice"; const val X_LEFT = "left"
        const val VOICE_OFF = 0; const val VOICE_BOTH = 1; const val VOICE_ONLY = 2
        private const val CHANNEL = "alarm"
        private const val NOTIF_ID = 77

        private val _ringing = MutableStateFlow(false)
        val ringing: StateFlow<Boolean> = _ringing

        fun start(ctx: Context, app: String, title: String, text: String, rule: Rule? = null) {
            val c = java.util.Calendar.getInstance()
            val now = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
            ContextCompat.startForegroundService(
                ctx, Intent(ctx, AlarmService::class.java)
                    .putExtra(X_APP, app).putExtra(X_TITLE, title).putExtra(X_TEXT, text)
                    .putExtra(X_RULE, rule?.name.orEmpty()).putExtra(X_TONE, rule?.tone.orEmpty())
                    .putExtra(X_VIB, rule?.vibrate ?: true).putExtra(X_VOL, rule?.volume ?: 100).putExtra(X_SNOOZE, rule?.snooze ?: 0).putExtra(X_VPAT, rule?.vibPattern ?: 0)
                    .putExtra(X_VOICE, rule?.voice ?: VOICE_OFF).putExtra(X_LEFT, rule?.let { Matcher.minutesLeft(it, now) } ?: 0)
            )
        }
    }
}
