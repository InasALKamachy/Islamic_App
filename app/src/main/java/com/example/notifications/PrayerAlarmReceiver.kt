package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.PrayerAlertMode
import com.example.data.model.PrayerKey
import com.example.data.model.SurahCatalog

class PrayerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        PrayerAlarmScheduler.ensureNotificationChannels(context)

        val prayerId = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_ID) ?: return
        val time24 = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_TIME_24) ?: return
        val minutesBefore = intent.getIntExtra(PrayerAlarmScheduler.EXTRA_MINUTES_BEFORE, 0)
        val useAdhan = intent.getBooleanExtra(PrayerAlarmScheduler.EXTRA_USE_ADHAN_SOUND, true)
        val alertMode = PrayerAlertMode.fromId(intent.getStringExtra(PrayerAlarmScheduler.EXTRA_ALERT_MODE))
        val customSoundId = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_CUSTOM_SOUND_ID)

        val key = PrayerKey.entries.firstOrNull { it.id == prayerId } ?: return

        val hasNotifPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val recordingActive = AudioPlaybackCoordinator.isMemorizationRecording()

        if (alertMode == PrayerAlertMode.FULL_ADHAN && minutesBefore == 0 && !recordingActive) {
            // Stop Quran audio before starting foreground adhan playback
            AudioPlaybackCoordinator.requestStopQuranAudio()
            AdhanPlaybackService.start(
                context = context,
                prayerName = key.arabicName,
                time24 = time24,
                soundId = customSoundId
            )
        } else if (hasNotifPermission) {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                key.ordinal,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (minutesBefore > 0) {
                "اقتربت صلاة ${key.arabicName}"
            } else {
                "حان الآن وقت صلاة ${key.arabicName}"
            }
            val text = when {
                recordingActive && alertMode == PrayerAlertMode.FULL_ADHAN ->
                    "أذان ${key.arabicName} ($time24) — تم كتم الصوت أثناء تسجيل التسميع"
                minutesBefore > 0 ->
                    "تبقى ${SurahCatalog.toArabicDigits(minutesBefore)} دقيقة على أذان ${key.arabicName} ($time24)"
                else ->
                    "أذان ${key.arabicName} الساعة $time24"
            }

            val channelId = when {
                recordingActive -> PrayerAlarmScheduler.CHANNEL_SILENT
                alertMode == PrayerAlertMode.NOTIFY_ONLY -> PrayerAlarmScheduler.CHANNEL_SILENT
                alertMode == PrayerAlertMode.VIBRATE_ONLY -> PrayerAlarmScheduler.CHANNEL_VIBRATE
                useAdhan -> PrayerAlarmScheduler.CHANNEL_ADHAN
                else -> PrayerAlarmScheduler.CHANNEL_DEFAULT
            }

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(openPending)
                .build()

            NotificationManagerCompat.from(context).notify(2000 + key.ordinal, notification)
        }

        // Automatically schedule tomorrow's occurrence for this prayer
        PrayerAlarmScheduler.schedulePrayerAlarm(
            context = context,
            key = key,
            time24 = time24,
            minutesBefore = minutesBefore,
            useAdhanSound = useAdhan,
            alertMode = alertMode,
            customSoundId = customSoundId
        )
    }
}
