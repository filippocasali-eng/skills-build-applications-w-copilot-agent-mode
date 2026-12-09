package com.fitpilot.ai.workout

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.fitpilot.ai.FitPilotApp
import com.fitpilot.ai.MainActivity
import com.fitpilot.ai.R
import com.fitpilot.ai.container
import com.fitpilot.ai.data.db.WorkoutSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service shown while a workout is active. The timer state is persisted as timestamps in the database
 * (startedAt, pausedAt, restEndsAt), so the service only renders it: it survives screen-off, app switching and process
 * death (the activity restarts the service on launch when a session is still ACTIVE).
 */
class WorkoutService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null
    private var restJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var alertedFor: Long? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val sessionId = intent?.getLongExtra(EXTRA_SESSION, -1L) ?: -1L
        startInForeground(baseNotification("Allenamento in corso", null, null).build())
        if (sessionId <= 0) { scope.launch { resolveActive() }; return START_STICKY }
        observe(sessionId)
        return START_STICKY
    }

    private suspend fun resolveActive() {
        val active = container.workouts.active()
        if (active == null) stopNow() else observe(active.id)
    }

    private fun observe(sessionId: Long) {
        observeJob?.cancel()
        observeJob = scope.launch {
            container.db.workouts().observe(sessionId).collectLatest { s ->
                if (s == null || s.status != "ACTIVE") { stopNow(); return@collectLatest }
                render(s)
                scheduleRestAlert(s)
            }
        }
    }

    private fun startInForeground(n: Notification) {
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(NOTIF_ID, n)
    }

    private fun contentIntent(): PendingIntent = PendingIntent.getActivity(this, 0,
        Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_WORKOUT).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun action(action: String, sessionId: Long, req: Int): PendingIntent = PendingIntent.getBroadcast(this, req,
        Intent(this, WorkoutActionReceiver::class.java).setAction(action).putExtra(EXTRA_SESSION, sessionId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun baseNotification(title: String, text: String?, s: WorkoutSessionEntity?) = NotificationCompat.Builder(this, FitPilotApp.CH_WORKOUT)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_WORKOUT)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(contentIntent())
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

    private fun render(s: WorkoutSessionEntity) {
        val now = System.currentTimeMillis()
        val restEnd = s.restEndsAt?.takeIf { it > now && s.pausedAt == null }
        val b = baseNotification(s.templateName, null, s)
        when {
            s.pausedAt != null -> b.setContentText("In pausa").setUsesChronometer(false)
                .addAction(0, "Riprendi", action(WorkoutActionReceiver.ACTION_RESUME, s.id, 1))
            restEnd != null -> {
                b.setContentText("Recupero in corso").setWhen(restEnd).setShowWhen(true).setUsesChronometer(true)
                if (Build.VERSION.SDK_INT >= 24) b.setChronometerCountDown(true)
                b.addAction(0, "−15 s", action(WorkoutActionReceiver.ACTION_REST_MINUS, s.id, 2))
                b.addAction(0, "+15 s", action(WorkoutActionReceiver.ACTION_REST_PLUS, s.id, 3))
                b.addAction(0, "Salta", action(WorkoutActionReceiver.ACTION_REST_SKIP, s.id, 4))
            }
            else -> {
                val elapsed = container.workouts.elapsedMs(s, now)
                b.setContentText("Durata allenamento").setWhen(now - elapsed).setShowWhen(true).setUsesChronometer(true)
                b.addAction(0, "Pausa", action(WorkoutActionReceiver.ACTION_PAUSE, s.id, 5))
            }
        }
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, b.build())
    }

    private fun scheduleRestAlert(s: WorkoutSessionEntity) {
        restJob?.cancel()
        val end = s.restEndsAt ?: run { releaseWakeLock(); return }
        if (s.pausedAt != null) { releaseWakeLock(); return }
        val wait = end - System.currentTimeMillis()
        if (wait <= 0) { releaseWakeLock(); return }
        acquireWakeLock(wait + 5_000)
        restJob = scope.launch {
            delay(wait)
            if (alertedFor != end) {
                alertedFor = end
                restFinishedAlert(s)
            }
            releaseWakeLock()
            container.db.workouts().get(s.id)?.let { render(it) }
        }
    }

    private suspend fun restFinishedAlert(s: WorkoutSessionEntity) {
        val settings = container.settings.current()
        if (!settings.notifications) return
        val n = NotificationCompat.Builder(this, FitPilotApp.CH_REST)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Recupero terminato")
            .setContentText("Pronto per la prossima serie di ${s.templateName}")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setTimeoutAfter(30_000)
            .setContentIntent(contentIntent())
            .apply {
                if (settings.restVibration) setVibrate(longArrayOf(0, 400, 200, 400)) else setVibrate(longArrayOf(0))
                if (!settings.restSound) setSilent(!settings.restVibration)
            }
            .build()
        getSystemService(NotificationManager::class.java).notify(REST_NOTIF_ID, n)
        if (settings.restVibration) Haptics.restFinished(this)
    }

    private fun acquireWakeLock(timeout: Long) {
        releaseWakeLock()
        wakeLock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FitPilot:rest").apply {
            setReferenceCounted(false); acquire(timeout.coerceAtMost(15 * 60_000L))
        }
    }

    private fun releaseWakeLock() { wakeLock?.takeIf { it.isHeld }?.release(); wakeLock = null }

    private fun stopNow() {
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SESSION = "session_id"
        const val NOTIF_ID = 1001
        const val REST_NOTIF_ID = 1002

        fun start(ctx: Context, sessionId: Long) {
            runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, WorkoutService::class.java).putExtra(EXTRA_SESSION, sessionId)) }
        }

        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, WorkoutService::class.java)) }
    }
}
