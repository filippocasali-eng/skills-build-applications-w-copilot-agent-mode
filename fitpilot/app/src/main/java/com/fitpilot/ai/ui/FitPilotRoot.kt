package com.fitpilot.ai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.unit.dp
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
import com.fitpilot.ai.ui.theme.FitIcons
import com.fitpilot.ai.ui.theme.FitPilotTheme
import com.fitpilot.ai.ui.theme.rememberHaptics
import com.fitpilot.ai.ui.today.todayGraph
import com.fitpilot.ai.ui.workouts.workoutsGraph

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.TODAY, "Oggi", FitIcons.Today),
    Tab(Routes.WORKOUTS, "Piano", FitIcons.Dumbbell),
    Tab(Routes.PROGRESS, "Progressi", FitIcons.Progress),
)
// Profile, settings, Coach and Nutrition open from the avatar button (ProfileAvatarButton) in each tab's top bar.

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
    val haptics = rememberHaptics()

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

    fun openTab(t: Tab, selected: Boolean) {
        if (!selected) haptics.tick()
        nav.go(t.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val host: @Composable (Modifier) -> Unit = { m ->
        NavHost(nav, startDestination = Routes.TODAY, modifier = m) {
            todayGraph(nav, activity)
            workoutsGraph(nav)
            progressGraph(nav)
            nutritionGraph(nav)
            coachGraph(nav)
            profileGraph(nav)
        }
    }

    // Adaptive shell: bottom bar on phones (Galaxy S24 Ultra included, ~412dp wide); on tablets, foldables and landscape
    // (>= 600dp) a navigation rail, with content kept at a readable width instead of stretched.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                if (showBar) NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxHeight()) {
                    Spacer(Modifier.weight(1f))
                    tabs.forEach { t ->
                        val selected = dest?.hierarchy?.any { it.route == t.route } == true
                        NavigationRailItem(
                            selected = selected, onClick = { openTab(t, selected) },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface, unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.semantics { contentDescription = "Sezione ${t.label}" },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    host(Modifier.widthIn(max = 760.dp).fillMaxSize())
                }
            }
        } else Scaffold(
            bottomBar = {
                if (showBar) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
                    tabs.forEach { t ->
                        val selected = dest?.hierarchy?.any { it.route == t.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { openTab(t, selected) },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface, unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.semantics { contentDescription = "Sezione ${t.label}" },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(bottom = if (showBar) padding.calculateBottomPadding() else 0.dp)) { host(Modifier) }
        }
    }
}
