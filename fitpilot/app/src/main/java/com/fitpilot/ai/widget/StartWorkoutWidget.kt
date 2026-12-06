package com.fitpilot.ai.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.fitpilot.ai.MainActivity
import com.fitpilot.ai.R
import com.fitpilot.ai.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Home-screen widget: one tap opens today's workout ready to start (or the one in progress). */
class StartWorkoutWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val subtitle = runCatching {
                    val c = context.container
                    val active = c.workouts.active()
                    when {
                        active != null -> "In corso: ${active.templateName}"
                        else -> {
                            val pid = c.repo.activeProfileId()
                            if (pid <= 0) "Configura il profilo" else c.repo.todayPlan(pid)?.let { p ->
                                (if (p.isToday) "Oggi: " else "Prossimo: ") + p.template.name
                            } ?: "Nessun programma attivo"
                        }
                    }
                }.getOrDefault("")
                ids.forEach { manager.updateAppWidget(it, views(context, subtitle)) }
            } finally { pending.finish() }
        }
    }

    companion object {
        fun views(ctx: Context, subtitle: String) = RemoteViews(ctx.packageName, R.layout.widget_start).apply {
            setTextViewText(R.id.widget_subtitle, subtitle)
            val intent = Intent(ctx, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_WORKOUT)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(ctx, 10, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }

        fun refresh(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            val ids = m.getAppWidgetIds(ComponentName(ctx, StartWorkoutWidget::class.java))
            if (ids.isNotEmpty()) ctx.sendBroadcast(Intent(ctx, StartWorkoutWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }
}
