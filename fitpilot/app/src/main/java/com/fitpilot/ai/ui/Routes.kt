package com.fitpilot.ai.ui

/** Navigation contract. Each feature package registers its own destinations through a NavGraphBuilder extension. */
object Routes {
    // Top-level tabs
    const val TODAY = "today"
    const val WORKOUTS = "workouts"
    const val PROGRESS = "progress"
    const val COACH = "coach"
    const val PROFILE = "profile"

    // Today / workout session (ui.today, ui.workout)
    const val CHECKIN = "checkin"
    const val ACTIVE_WORKOUT = "workout/active"
    const val WORKOUT_SUMMARY = "workout/summary/{sessionId}"
    fun workoutSummary(id: Long) = "workout/summary/$id"

    // Workouts tab (ui.workouts, ui.library)
    const val PROGRAM = "workouts/program"
    const val PLAN_WIZARD = "workouts/plan_wizard"
    const val CALENDAR = "workouts/calendar"
    const val HISTORY = "workouts/history"
    const val SESSION_DETAIL = "workouts/session/{sessionId}"
    fun sessionDetail(id: Long) = "workouts/session/$id"
    const val ROUTINE_EDITOR = "workouts/routine/{programId}"
    fun routineEditor(programId: Long) = "workouts/routine/$programId"
    const val LIBRARY = "library?pick={pick}"
    /** pick = null to browse; "add" or "swap:<exerciseId>" to return a choice through savedStateHandle[PICKED_EXERCISE]. */
    fun library(pick: String? = null) = if (pick == null) "library" else "library?pick=$pick"
    const val EXERCISE_DETAIL = "exercise/{exerciseId}"
    fun exerciseDetail(id: String) = "exercise/$id"
    const val PICKED_EXERCISE = "picked_exercise"

    // Progress tab (ui.progress, ui.musclemap)
    const val MUSCLE_MAP = "progress/musclemap"
    const val BODY = "progress/body"
    const val RECORDS = "progress/records"
    const val PHOTOS = "progress/photos"
    const val REPORT = "progress/report"

    // Nutrition (ui.nutrition)
    const val NUTRITION = "nutrition"
    const val BARCODE = "nutrition/barcode"
    const val RECIPES = "nutrition/recipes"
    const val SHOPPING = "nutrition/shopping"

    // Profile (ui.profile)
    const val PROFILE_EDIT = "profile/edit"
    const val GYMS = "profile/gyms"
    const val SETTINGS = "profile/settings"
    const val DATA = "profile/data"
    const val CALCULATORS = "profile/calculators"
    const val HEALTH = "profile/health"
    const val COACH_SETTINGS = "profile/coach"
    const val PRIVACY = "profile/privacy"
    const val ABOUT = "profile/about"
}

private val mainHandler by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }

private inline fun onMain(crossinline block: () -> Unit) {
    if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) block() else mainHandler.post { block() }
}

/** Navigation must happen on the main thread; these wrappers guarantee it even when called after a suspend call
 *  that resumed elsewhere (e.g. right after a Room transaction). */
fun androidx.navigation.NavController.go(route: String, builder: androidx.navigation.NavOptionsBuilder.() -> Unit = {}) =
    onMain { navigate(route, builder) }

fun androidx.navigation.NavController.back() = onMain { popBackStack() }

fun androidx.navigation.NavController.backTo(route: String, inclusive: Boolean) = onMain { popBackStack(route, inclusive) }
