package com.fitpilot.ai.ui.workouts

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.library.ExerciseDetailScreen
import com.fitpilot.ai.ui.library.ExerciseLibraryScreen

/** Workouts tab + exercise library destinations. */
fun NavGraphBuilder.workoutsGraph(nav: NavHostController) {
    composable(Routes.WORKOUTS) { WorkoutsScreen(nav) }
    composable(Routes.PROGRAM) { ProgramScreen(nav) }
    composable(Routes.PLAN_WIZARD) { PlanWizardScreen(nav) }
    composable(Routes.CALENDAR) { CalendarScreen(nav) }
    composable(Routes.HISTORY) { HistoryScreen(nav) }
    composable(
        Routes.SESSION_DETAIL,
        arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
    ) { entry ->
        SessionDetailScreen(nav, entry.arguments?.getLong("sessionId") ?: 0L)
    }
    composable(
        Routes.ROUTINE_EDITOR,
        arguments = listOf(navArgument("programId") { type = NavType.LongType }),
    ) { entry ->
        RoutineEditorScreen(nav, entry, entry.arguments?.getLong("programId") ?: 0L)
    }
    composable(
        Routes.LIBRARY,
        arguments = listOf(navArgument("pick") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { entry ->
        ExerciseLibraryScreen(nav, entry.arguments?.getString("pick"))
    }
    composable(
        Routes.EXERCISE_DETAIL,
        arguments = listOf(navArgument("exerciseId") { type = NavType.StringType }),
    ) { entry ->
        ExerciseDetailScreen(nav, entry.arguments?.getString("exerciseId").orEmpty())
    }
}
