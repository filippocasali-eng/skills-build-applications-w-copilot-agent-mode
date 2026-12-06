package com.fitpilot.ai.ui.nutrition

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.fitpilot.ai.data.Meal
import com.fitpilot.ai.ui.Routes

/** Nutrition destinations: diary, barcode scanner (plain and with preset day/meal), recipes, meal plan + shopping list. */
fun NavGraphBuilder.nutritionGraph(nav: NavHostController) {
    composable(Routes.NUTRITION) { NutritionScreen(nav) }
    composable(Routes.BARCODE) { BarcodeScannerScreen(nav) }
    composable(
        SCAN_ROUTE,
        arguments = listOf(
            navArgument("day") { type = NavType.LongType; defaultValue = -1L },
            navArgument("meal") { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { entry ->
        val day = entry.arguments?.getLong("day", -1L) ?: -1L
        val mealName = entry.arguments?.getString("meal")
        BarcodeScannerScreen(
            nav,
            presetDay = day.takeIf { it >= 0 },
            presetMeal = Meal.entries.firstOrNull { it.name == mealName },
        )
    }
    composable(Routes.RECIPES) { RecipesScreen(nav) }
    composable(Routes.SHOPPING) { ShoppingScreen(nav) }
}
