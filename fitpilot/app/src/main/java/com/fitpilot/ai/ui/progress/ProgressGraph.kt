package com.fitpilot.ai.ui.progress

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.musclemap.MuscleMapScreen

/** Progress tab: analytics, muscle map, body measurements, records, photos and reports. */
fun NavGraphBuilder.progressGraph(nav: NavHostController) {
    composable(Routes.PROGRESS) { ProgressScreen(nav) }
    composable(Routes.MUSCLE_MAP) { MuscleMapScreen(nav) }
    composable(Routes.BODY) { BodyScreen(nav) }
    composable(Routes.RECORDS) { RecordsScreen(nav) }
    composable(Routes.PHOTOS) { PhotosScreen(nav) }
    composable(Routes.REPORT) { ReportScreen(nav) }
}
