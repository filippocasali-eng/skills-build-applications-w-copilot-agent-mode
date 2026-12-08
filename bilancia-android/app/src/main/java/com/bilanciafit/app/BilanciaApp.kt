package com.bilanciafit.app

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.bilanciafit.app.ble.ScaleBle
import com.bilanciafit.app.data.BilanciaDb
import com.bilanciafit.app.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class BilanciaApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val db by lazy { BilanciaDb.build(this) }
    val settings by lazy { SettingsStore(this) }
    val ble by lazy { ScaleBle(this, scope) }

    override fun onCreate() {
        super.onCreate()
        val ch = NotificationChannel(Reminders.CHANNEL, "Promemoria pesata", NotificationManager.IMPORTANCE_DEFAULT)
        ch.description = "Ti ricorda di pesarti agli orari scelti"
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }
}

/** Up to two daily weighing reminders, as in the original app. */
object Reminders {
    const val CHANNEL = "reminders"

    fun schedule(ctx: Context, r1: Int, r2: Int) {
        val wm = WorkManager.getInstance(ctx)
        listOf("reminder1" to r1, "reminder2" to r2).forEach { (name, minutes) ->
            if (minutes < 0) { wm.cancelUniqueWork(name); return@forEach }
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(minutes / 60, minutes % 60)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val delay = java.time.Duration.between(now, next).toMillis()
            val req = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf("slot" to name))
                .build()
            wm.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as BilanciaApp
        // Skip the reminder when someone already weighed in today.
        val last = app.db.dao().lastTime().first()
        if (last != null) {
            val d = java.time.Instant.ofEpochMilli(last).atZone(ZoneId.systemDefault()).toLocalDate()
            if (d == LocalDate.now()) return Result.success()
        }
        if (ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            android.os.Build.VERSION.SDK_INT >= 33) return Result.success()
        val open = PendingIntent.getActivity(
            applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(applicationContext, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("È ora di pesarti")
            .setContentText("Sali sulla bilancia: bastano 10 secondi per tenere traccia dei progressi.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(applicationContext).notify(inputData.getString("slot").hashCode(), n) }
        return Result.success()
    }
}
