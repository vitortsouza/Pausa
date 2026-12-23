package com.pausa.app.platform

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.pausa.app.MainActivity
import com.pausa.app.data.Reminder
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationManager: NotificationManager,
) {
    init {
        createChannels()
    }

    /**
     * On Android 8+ sound and vibration are controlled by the channel, not by the notification.
     * Each base type gets 4 channel variants so the in-app sound/vibration settings really work.
     */
    private fun createChannels() {
        // Remove channels created by versions <= 1.2.0.
        listOf("eyes", "water", "stretch", "custom", "pomodoro").forEach {
            notificationManager.deleteNotificationChannel(it)
        }
        val bases = listOf("reminders" to "Lembretes", "pomodoro" to "Pomodoro")
        val channels = buildList {
            bases.forEach { (base, name) ->
                add(NotificationChannel("${base}_alert", "$name (som e vibração)", NotificationManager.IMPORTANCE_HIGH))
                add(
                    NotificationChannel("${base}_sound", "$name (som)", NotificationManager.IMPORTANCE_HIGH).apply {
                        enableVibration(false)
                    },
                )
                add(
                    NotificationChannel("${base}_vibrate", "$name (vibração)", NotificationManager.IMPORTANCE_HIGH).apply {
                        setSound(null, null)
                    },
                )
                add(
                    NotificationChannel("${base}_silent", "$name (silencioso)", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        setSound(null, null)
                        enableVibration(false)
                    },
                )
            }
            add(
                NotificationChannel("focus_ongoing", "Foco em andamento", NotificationManager.IMPORTANCE_LOW).apply {
                    setSound(null, null)
                    enableVibration(false)
                },
            )
        }
        notificationManager.createNotificationChannels(channels)
    }

    internal fun channelFor(base: String, sound: Boolean, vibrate: Boolean): String = when {
        sound && vibrate -> "${base}_alert"
        sound -> "${base}_sound"
        vibrate -> "${base}_vibrate"
        else -> "${base}_silent"
    }

    fun showReminder(reminder: Reminder, soundEnabled: Boolean = true, vibrateEnabled: Boolean = true) {
        val effectiveSound = soundEnabled && reminder.sound
        val effectiveVibrate = vibrateEnabled && reminder.vibrate
        val channelId = channelFor("reminders", effectiveSound, effectiveVibrate)
        val notifId = reminder.id.hashCode()

        val openIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val doneIntent = actionIntent(reminder.id, NotificationActionReceiver.ACTION_DONE, notifId + 1)
        val snoozeIntent = actionIntent(reminder.id, NotificationActionReceiver.ACTION_SNOOZE, notifId + 2)

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("${reminder.emoji} ${reminder.title}")
            .setContentText(reminder.message)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .addAction(0, "Feito", doneIntent)
            .addAction(0, "Adiar 5 min", snoozeIntent)
            .build()

        notificationManager.notify(notifId, notification)
    }

    fun showPomodoroOngoing(title: String, endsAtMs: Long) {
        val notification = NotificationCompat.Builder(context, "focus_ongoing")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setWhen(endsAtMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        notificationManager.notify(POMODORO_ONGOING_ID, notification)
    }

    fun cancelPomodoroOngoing() {
        notificationManager.cancel(POMODORO_ONGOING_ID)
    }

    fun showPomodoroPhaseAlert(
        title: String,
        message: String,
        soundEnabled: Boolean = true,
        vibrateEnabled: Boolean = true,
    ) {
        val channelId = channelFor("pomodoro", soundEnabled, vibrateEnabled)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(POMODORO_ALERT_ID, notification)
    }

    fun cancel(reminderId: String) {
        notificationManager.cancel(reminderId.hashCode())
    }

    private fun actionIntent(reminderId: String, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val POMODORO_ONGOING_ID = 9001
        private const val POMODORO_ALERT_ID = 9002
    }
}
