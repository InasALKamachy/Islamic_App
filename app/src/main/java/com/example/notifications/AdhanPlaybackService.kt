package com.example.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.AdhanAudioManager
import com.example.data.preferences.PrayerPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AdhanPlaybackService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private val safetyStopRunnable = Runnable { stopPlaybackAndService() }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            stopPlaybackAndService()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        PrayerAlarmScheduler.ensureNotificationChannels(this)
        when (intent?.action) {
            ACTION_STOP -> {
                stopPlaybackAndService()
                return START_NOT_STICKY
            }
            ACTION_PLAY -> {
                if (AudioPlaybackCoordinator.isMemorizationRecording()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: "الصلاة"
                val time24 = intent.getStringExtra(EXTRA_TIME_24).orEmpty()
                val soundId = intent.getStringExtra(EXTRA_SOUND_ID)

                startForegroundNotification(prayerName, time24)
                AudioPlaybackCoordinator.requestStopQuranAudio()

                serviceScope.launch {
                    val fileToPlay = if (!soundId.isNullOrBlank()) {
                        val state = PrayerPreferences(this@AdhanPlaybackService).stateFlow.first()
                        val sound = state.importedSounds.firstOrNull { it.id == soundId }
                        sound?.let { AdhanAudioManager.getSoundFile(this@AdhanPlaybackService, it.fileName) }
                    } else null

                    startMediaPlayback(fileToPlay?.absolutePath)
                }
            }
            else -> {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundNotification(prayerName: String, time24: String) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            9101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AdhanPlaybackService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            9102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = if (time24.isNotBlank()) "أذان $prayerName — الساعة $time24" else "جارٍ تشغيل أذان $prayerName"
        val notification = NotificationCompat.Builder(this, PrayerAlarmScheduler.CHANNEL_SERVICE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("حان الآن وقت صلاة $prayerName")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.adhan_stop_notif_action),
                stopPending
            )
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun requestAudioFocus(): Boolean {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager = am
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
            audioFocusRequest = req
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_ALARM,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(focusChangeListener)
        }
    }

    private fun startMediaPlayback(customFilePath: String?) {
        releasePlayer()
        requestAudioFocus()

        val mp = MediaPlayer()
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            mp.setAudioAttributes(attrs)

            if (!customFilePath.isNullOrBlank()) {
                mp.setDataSource(customFilePath)
            } else {
                val resUri = Uri.parse("android.resource://$packageName/${R.raw.adhan_chime}")
                mp.setDataSource(this, resUri)
            }
            mp.setOnCompletionListener { stopPlaybackAndService() }
            mp.setOnErrorListener { _, _, _ ->
                stopPlaybackAndService()
                true
            }
            mp.prepare()
            mp.start()
            mediaPlayer = mp
            AudioPlaybackCoordinator.setAdhanPlaying(true)

            handler.removeCallbacks(safetyStopRunnable)
            handler.postDelayed(safetyStopRunnable, MAX_PLAYBACK_MS)
        } catch (_: Exception) {
            runCatching { mp.release() }
            stopPlaybackAndService()
        }
    }

    private fun releasePlayer() {
        handler.removeCallbacks(safetyStopRunnable)
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        AudioPlaybackCoordinator.setAdhanPlaying(false)
        abandonAudioFocus()
    }

    private fun stopPlaybackAndService() {
        releasePlayer()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        releasePlayer()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY = "com.example.action.PLAY_ADHAN"
        const val ACTION_STOP = "com.example.action.STOP_ADHAN"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_TIME_24 = "extra_time_24"
        const val EXTRA_SOUND_ID = "extra_sound_id"
        private const val NOTIFICATION_ID = 7701
        private const val MAX_PLAYBACK_MS = 7L * 60L * 1000L

        fun start(context: Context, prayerName: String, time24: String, soundId: String?) {
            val intent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_PRAYER_NAME, prayerName)
                putExtra(EXTRA_TIME_24, time24)
                putExtra(EXTRA_SOUND_ID, soundId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            if (!AudioPlaybackCoordinator.isAdhanPlaying.value) return
            val intent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
