package com.fitpilot.ai

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.fitpilot.ai.data.FitRepository
import com.fitpilot.ai.data.SettingsStore
import com.fitpilot.ai.data.WorkoutManager
import com.fitpilot.ai.data.db.AppDatabase
import com.fitpilot.ai.features.backup.BackupManager
import com.fitpilot.ai.features.coach.CoachService
import com.fitpilot.ai.features.health.HealthConnectManager
import com.fitpilot.ai.features.nutrition.NutritionRepository
import com.fitpilot.ai.features.security.SecretStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers

/** Manual dependency container (no reflection, no code generation): simple and testable. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: AppDatabase = AppDatabase.build(context)
    val settings = SettingsStore(context)
    val repo = FitRepository(context, db, settings)
    val workouts = WorkoutManager(repo)
    val secrets = SecretStore(context)
    val nutrition = NutritionRepository(context, repo, settings)
    val coach = CoachService(repo, workouts, nutrition, secrets, settings)
    val health = HealthConnectManager(context, repo, settings)
    val backup = BackupManager(context, repo, settings, secrets)
}

class FitPilotApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createChannels(this)
    }

    companion object {
        const val CH_WORKOUT = "workout"
        const val CH_REST = "rest_end"
        const val CH_REMINDER = "reminders"

        fun createChannels(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH_WORKOUT, ctx.getString(R.string.notif_channel_workout), NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            })
            nm.createNotificationChannel(NotificationChannel(CH_REST, ctx.getString(R.string.notif_channel_rest), NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400)
            })
            nm.createNotificationChannel(NotificationChannel(CH_REMINDER, ctx.getString(R.string.notif_channel_reminders), NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as FitPilotApp).container
