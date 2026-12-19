package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import com.example.R
import com.example.data.model.PrayerAlertMode
import com.example.data.model.PrayerKey
import com.example.data.preferences.SavedPrayerState
import java.util.Calendar

object PrayerAlarmScheduler {
    const val CHANNEL_ADHAN = "prayer_reminders_adhan"
    const val CHANNEL_DEFAULT = "prayer_reminders_default"
    const val CHANNEL_SERVICE = "adhan_foreground_service"
    const val CHANNEL_SILENT = "prayer_reminders_silent"
    const val CHANNEL_VIBRATE = "prayer_reminders_vibrate"

    const val EXTRA_PRAYER_ID = "extra_prayer_id"
    const val EXTRA_TIME_24 = "extra_time_24"
    const val EXTRA_MINUTES_BEFORE = "extra_minutes_before"
    const val EXTRA_USE_ADHAN_SOUND = "extra_use_adhan_sound"
    const val EXTRA_ALERT_MODE = "extra_alert_mode"
    const val EXTRA_CUSTOM_SOUND_ID = "extra_custom_sound_id"

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val adhanUri = Uri.parse("android.resource://${context.packageName}/${R.raw.adhan_chime}")
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val adhanChannel = NotificationChannel(
            CHANNEL_ADHAN,
            context.getString(R.string.p2_notif_channel_adhan),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "تنبيهات مواقيت الصلاة من تطبيق محياي مع نغمة هادئة"
            enableVibration(true)
            setSound(adhanUri, audioAttrs)
        }

        val defaultChannel = NotificationChannel(
            CHANNEL_DEFAULT,
            context.getString(R.string.p2_notif_channel_default),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "تنبيهات مواقيت الصلاة من تطبيق محياي بصوت النظام الافتراضي"
            enableVibration(true)
        }

        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE,
            context.getString(R.string.adhan_channel_service),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "إشعار تشغيل الأذان في الخلفية مع زر الإيقاف"
            setSound(null, null)
            enableVibration(false)
        }

        val silentChannel = NotificationChannel(
            CHANNEL_SILENT,
            context.getString(R.string.adhan_channel_silent),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "إشعار صلاة بدون صوت أو اهتزاز"
            setSound(null, null)
            enableVibration(false)
        }

        val vibrateChannel = NotificationChannel(
            CHANNEL_VIBRATE,
            context.getString(R.string.adhan_channel_vibrate),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "تنبيه صلاة بالاهتزاز فقط"
            setSound(null, null)
            enableVibration(true)
        }

        nm.createNotificationChannel(adhanChannel)
        nm.createNotificationChannel(defaultChannel)
        nm.createNotificationChannel(serviceChannel)
        nm.createNotificationChannel(silentChannel)
        nm.createNotificationChannel(vibrateChannel)
    }

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun rescheduleAll(context: Context, state: SavedPrayerState) {
        ensureNotificationChannels(context)
        PrayerKey.entries
            .filter { it.isReminderEligible }
            .forEach { key ->
                val cfg = state.reminders[key]
                val time24 = state.cachedTimings[key]
                if (cfg != null && cfg.enabled && !time24.isNullOrBlank()) {
                    schedulePrayerAlarm(
                        context = context,
                        key = key,
                        time24 = time24,
                        minutesBefore = cfg.minutesBefore,
                        useAdhanSound = state.useAdhanSound,
                        alertMode = cfg.alertMode,
                        customSoundId = cfg.customSoundId ?: state.defaultAdhanSoundId
                    )
                } else {
                    cancelPrayerAlarm(context, key)
                }
            }
    }

    fun schedulePrayerAlarm(
        context: Context,
        key: PrayerKey,
        time24: String,
        minutesBefore: Int,
        useAdhanSound: Boolean,
        alertMode: PrayerAlertMode = PrayerAlertMode.SHORT_ALERT,
        customSoundId: String? = null
    ) {
        val triggerMillis = computeNextTriggerMillis(time24, minutesBefore) ?: return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            putExtra(EXTRA_PRAYER_ID, key.id)
            putExtra(EXTRA_TIME_24, time24)
            putExtra(EXTRA_MINUTES_BEFORE, minutesBefore)
            putExtra(EXTRA_USE_ADHAN_SOUND, useAdhanSound)
            putExtra(EXTRA_ALERT_MODE, alertMode.id)
            putExtra(EXTRA_CUSTOM_SOUND_ID, customSoundId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            key.ordinal + 100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        }
    }

    fun cancelPrayerAlarm(context: Context, key: PrayerKey) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, PrayerAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            key.ordinal + 100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    fun computeNextTriggerMillis(time24: String, minutesBefore: Int): Long? {
        val parts = time24.split(":")
        if (parts.size < 2) return null
        val hour = parts[0].trim().toIntOrNull() ?: return null
        val minute = parts[1].trim().toIntOrNull() ?: return null

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, -minutesBefore)
        }
        if (cal.timeInMillis <= System.currentTimeMillis() + 1000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }
}
