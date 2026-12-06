package com.fitpilot.ai

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.fitpilot.ai.ui.FitPilotRoot
import com.fitpilot.ai.workout.WorkoutService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** Pending deep link from the widget / notification, consumed by the navigation host. */
    val pendingAction = MutableStateFlow<String?>(null)
    /** In-app route requested programmatically (instrumented UI tour); consumed by the navigation host. */
    val requestedRoute = MutableStateFlow<String?>(null)
    private val ready = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { !ready.value }
        enableEdgeToEdge()
        // Only on a fresh start: after a rotation the shortcut/notification action must not navigate again.
        if (savedInstanceState == null) pendingAction.value = intent?.action
        lifecycleScope.launch {
            container.repo.seedIfNeeded()
            // Session recovery: an ACTIVE workout survives process death and resumes its notification/timer.
            container.workouts.active()?.let { WorkoutService.start(this@MainActivity, it.id) }
            ready.value = true
        }
        setContent { FitPilotRoot(this) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingAction.value = intent.action
    }

    fun keepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        const val ACTION_OPEN_WORKOUT = "com.fitpilot.ai.OPEN_WORKOUT"
    }
}
