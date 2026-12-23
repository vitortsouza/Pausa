package com.pausa.app.platform

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.pausa.app.MainActivity
import com.pausa.app.R
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PausaWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PausaWidgetUpdater.update(context)
            } catch (t: Throwable) {
                Log.e("PausaWidget", "Widget update failed", t)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** Renders the next enabled reminder in the home-screen widget. */
object PausaWidgetUpdater {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun reminderDao(): ReminderDao
        fun settingsStore(): SettingsDataStore
    }

    suspend fun update(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, PausaWidgetProvider::class.java))
        if (ids.isEmpty()) return

        val entry = EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
        val reminders = entry.reminderDao().observeAll().first()
        val settings = entry.settingsStore().settings.first()
        val now = System.currentTimeMillis()
        val next = reminders.filter { it.enabled }.minByOrNull { it.nextTriggerAt }

        val title: String
        val subtitle: String
        when {
            settings.allPaused -> {
                title = "⏸ Tudo pausado"
                subtitle = "Toque para retomar"
            }
            next == null -> {
                title = "🌿 Pausa"
                subtitle = "Nenhum lembrete ativo"
            }
            else -> {
                title = "${next.emoji} ${next.title}"
                subtitle = "Próximo em ${formatRemaining(next.nextTriggerAt - now)}"
            }
        }

        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_pausa).apply {
                setTextViewText(R.id.widget_title, title)
                setTextViewText(R.id.widget_subtitle, subtitle)
                setOnClickPendingIntent(R.id.widget_root, openIntent)
            }
            manager.updateAppWidget(id, views)
        }
    }

    private fun formatRemaining(ms: Long): String {
        val totalMin = (ms.coerceAtLeast(0L) / 60_000L)
        return when {
            totalMin >= 60 -> "${totalMin / 60}h${(totalMin % 60).toString().padStart(2, '0')}"
            else -> "${totalMin} min"
        }
    }
}
