package com.fitpilot.ai.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fitpilot.ai.MainActivity
import com.fitpilot.ai.ui.coach.coachGraph
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.nutrition.nutritionGraph
import com.fitpilot.ai.ui.onboarding.OnboardingScreen
import com.fitpilot.ai.ui.profile.profileGraph
import com.fitpilot.ai.ui.progress.progressGraph
import com.fitpilot.ai.ui.theme.FitPilotTheme
import com.fitpilot.ai.ui.today.todayGraph
import com.fitpilot.ai.ui.workouts.workoutsGraph

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.TODAY, "Oggi", Icons.Filled.Home),
    Tab(Routes.WORKOUTS, "Allenamenti", Icons.Filled.DateRange),
    Tab(Routes.PROGRESS, "Progressi", Icons.Filled.Star),
    Tab(Routes.COACH, "Coach", Icons.Filled.Face),
    Tab(Routes.PROFILE, "Profilo", Icons.Filled.Person),
)

@Composable
fun FitPilotRoot(activity: MainActivity) {
    val settings = rememberSettings()
    FitPilotTheme(mode = settings.themeMode, dynamic = settings.dynamicColor) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                settings.activeProfileId < 0 -> LoadingBox()
                settings.activeProfileId == 0L -> OnboardingScreen(onDone = {})
                else -> MainScaffold(activity)
            }
        }
    }
}

@Composable
private fun MainScaffold(activity: MainActivity) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val showBar = tabs.any { t -> dest?.hierarchy?.any { it.route == t.route } == true }
    val pending by activity.pendingAction.collectAsState()

    LaunchedEffect(pending) {
        if (pending == MainActivity.ACTION_OPEN_WORKOUT) {
            activity.pendingAction.value = null
            nav.go(Routes.ACTIVE_WORKOUT) { launchSingleTop = true }
        }
    }

    val requested by activity.requestedRoute.collectAsState()
    LaunchedEffect(requested) {
        val r = requested ?: return@LaunchedEffect
        activity.requestedRoute.value = null
        nav.go(r) { launchSingleTop = true }
    }

    Scaffold(
        bottomBar = {
            if (showBar) NavigationBar {
                tabs.forEach { t ->
                    val selected = dest?.hierarchy?.any { it.route == t.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            nav.go(t.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                        modifier = Modifier.semantics { contentDescription = "Sezione ${t.label}" },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(bottom = if (showBar) padding.calculateBottomPadding() else androidx.compose.ui.unit.Dp(0f))) {
            NavHost(nav, startDestination = Routes.TODAY) {
                todayGraph(nav, activity)
                workoutsGraph(nav)
                progressGraph(nav)
                nutritionGraph(nav)
                coachGraph(nav)
                profileGraph(nav)
            }
        }
    }
}
