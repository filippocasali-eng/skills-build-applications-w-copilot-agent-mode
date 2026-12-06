package com.fitpilot.ai.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.fitpilot.ai.AppContainer
import com.fitpilot.ai.container
import com.fitpilot.ai.data.AppSettings

/** Dependency access from composables. */
@Composable
fun rememberContainer(): AppContainer {
    val ctx = LocalContext.current
    return remember { ctx.container }
}

@Composable
fun rememberSettings(): AppSettings {
    val c = rememberContainer()
    val s by c.settings.flow.collectAsState(initial = AppSettings(activeProfileId = -1))
    return s
}

/** Active profile id (0 = none yet, -1 = still loading). */
@Composable
fun rememberActivePid(): Long = rememberSettings().activeProfileId
