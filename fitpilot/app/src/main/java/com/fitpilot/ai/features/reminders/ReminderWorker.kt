package com.fitpilot.ai.features.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fitpilot.ai.FitPilotApp
import com.fitpilot.ai.MainActivity
import com.fitpilot.ai.R
import com.fitpilot.ai.container
import com.fitpilot.engine.schedule.SessionStatus
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Daily workout reminder. Posts a notification only when today has a PLANNED session of the active program and no
 * workout has been completed today. No personal data is logged.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val c = ctx.container
        val s = c.settings.current()
        if (!s.reminderEnabled || !s.notifications) return Result.success()
        val pid = s.activeProfileId
        if (pid <= 0) return Result.success()
        val today = c.repo.today()
        if (s.vacationUntilEpochDay >= today) return Result.success()
        val program = c.db.programs().active(pid) ?: return Result.success()
        val session = c.db.programs().scheduled(program.id)
            .firstOrNull { it.epochDay == today && it.status == SessionStatus.PLANNED.name } ?: return Result.success()
        val zone = c.repo.zone()
        val doneToday = c.db.workouts().completed(pid).any { w ->
            Instant.ofEpochMilli(w.startedAt).atZone(zone).toLocalDate().toEpochDay() == today
        }
        if (doneToday) return Result.success()
        if (!canNotify(ctx)) return Result.success()
        val name = c.db.programs().templates(program.id).firstOrNull { it.dayIndex == session.templateIndex }?.name ?: "allenamento in programma"
        val intent = Intent(ctx, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_WORKOUT)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(ctx, REQUEST_CODE, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, FitPilotApp.CH_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Oggi: $name")
            .setContentText("Tocca per iniziare l'allenamento di oggi.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, n)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call: nothing to do.
        }
        return Result.success()
    }

    companion object {
        private const val NOTIFICATION_ID = 4201
        private const val REQUEST_CODE = 4201

        fun canNotify(ctx: Context): Boolean {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return false
            return NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        }
    }
}

/** Scheduling of the daily reminder as a unique periodic work (24 h) aligned to the chosen local time. */
object Reminders {
    private const val WORK_NAME = "fitpilot_daily_reminder"

    fun schedule(context: Context, hour: Int, minute: Int) {
        val delay = initialDelayMs(ZonedDateTime.now(ZoneId.systemDefault()), hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }

    /** Milliseconds from [now] to the next occurrence of hour:minute in the same zone (tomorrow if already passed). */
    fun initialDelayMs(now: ZonedDateTime, hour: Int, minute: Int): Long {
        var next = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }
}
