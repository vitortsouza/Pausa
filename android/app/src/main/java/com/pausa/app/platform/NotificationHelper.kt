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

    private fun createChannels() {
        val channels = listOf(
            NotificationChannel("eyes", "Olhos", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel("water", "Água", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel("stretch", "Alongamento", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel("custom", "Personalizados", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel("pomodoro", "Pomodoro", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel("focus_ongoing", "Foco em andamento", NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
                enableVibration(false)
            },
        )
        notificationManager.createNotificationChannels(channels)
    }

    fun showReminder(reminder: Reminder, soundEnabled: Boolean = true, vibrateEnabled: Boolean = true) {
        val effectiveSound = soundEnabled && reminder.sound
        val effectiveVibrate = vibrateEnabled && reminder.vibrate
        val channelId = if (reminder.builtin) reminder.id else "custom"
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
            .setSound(if (effectiveSound) android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION) else null)
            .setVibrate(if (effectiveVibrate) longArrayOf(0L, 250L, 250L, 250L) else longArrayOf(0L))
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

    fun showPomodoroPhaseAlert(title: String, message: String) {
        val notification = NotificationCompat.Builder(context, "pomodoro")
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
