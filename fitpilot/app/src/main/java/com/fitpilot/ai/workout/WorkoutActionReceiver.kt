package com.fitpilot.ai.workout

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fitpilot.ai.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Quick actions from the ongoing-workout notification. Every change is persisted; the service re-renders from the DB. */
class WorkoutActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sid = intent.getLongExtra(WorkoutService.EXTRA_SESSION, -1L)
        if (sid <= 0) return
        val pending = goAsync()
        val w = context.container.workouts
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_REST_PLUS -> w.adjustRest(sid, 15)
                    ACTION_REST_MINUS -> w.adjustRest(sid, -15)
                    ACTION_REST_SKIP -> w.skipRest(sid)
                    ACTION_PAUSE -> w.pause(sid)
                    ACTION_RESUME -> w.resume(sid)
                }
            } finally { pending.finish() }
        }
    }

    companion object {
        const val ACTION_REST_PLUS = "com.fitpilot.ai.REST_PLUS"
        const val ACTION_REST_MINUS = "com.fitpilot.ai.REST_MINUS"
        const val ACTION_REST_SKIP = "com.fitpilot.ai.REST_SKIP"
        const val ACTION_PAUSE = "com.fitpilot.ai.PAUSE"
        const val ACTION_RESUME = "com.fitpilot.ai.RESUME"
    }
}
