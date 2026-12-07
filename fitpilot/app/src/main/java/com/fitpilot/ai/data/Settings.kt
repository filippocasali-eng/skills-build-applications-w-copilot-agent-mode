package com.fitpilot.ai.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fitpilot_settings")

enum class ThemeMode(val labelIt: String) { SYSTEM("Come il sistema"), LIGHT("Chiaro"), DARK("Scuro") }
enum class CoachProvider(val labelIt: String, val defaultModel: String, val host: String) {
    NONE("Solo coach locale", "", ""),
    ANTHROPIC("Anthropic Claude", "claude-opus-5-5", "api.anthropic.com"),
    OPENAI("OpenAI", "gpt-4.1-mini", "api.openai.com"),
    GEMINI("Google Gemini", "gemini-2.5-flash", "generativelanguage.googleapis.com"),
}

@kotlinx.serialization.Serializable
data class AppSettings(
    val activeProfileId: Long = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val notifications: Boolean = true,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 0,
    val restVibration: Boolean = true,
    val restSound: Boolean = false,
    val coachProvider: CoachProvider = CoachProvider.NONE,
    val coachModel: String = "",
    val coachConsent: Boolean = false,
    val offConsent: Boolean = false,
    val healthConnectEnabled: Boolean = false,
    val healthConnectLastSync: Long = 0,
    val vacationUntilEpochDay: Long = 0,
    val homeMode: Boolean = false,
    val seedVersion: Int = 0,
    val keepScreenOn: Boolean = true,
    /** Usual time available for a session in minutes; 0 = use the full planned session. */
    val preferredMinutes: Int = 0,
)

class SettingsStore(private val context: Context) {
    private object K {
        val profile = longPreferencesKey("active_profile")
        val theme = stringPreferencesKey("theme")
        val dynamic = booleanPreferencesKey("dynamic_color")
        val notifications = booleanPreferencesKey("notifications")
        val reminder = booleanPreferencesKey("reminder")
        val reminderHour = intPreferencesKey("reminder_hour")
        val reminderMinute = intPreferencesKey("reminder_minute")
        val vibration = booleanPreferencesKey("rest_vibration")
        val sound = booleanPreferencesKey("rest_sound")
        val provider = stringPreferencesKey("coach_provider")
        val model = stringPreferencesKey("coach_model")
        val coachConsent = booleanPreferencesKey("coach_consent")
        val offConsent = booleanPreferencesKey("off_consent")
        val hc = booleanPreferencesKey("hc_enabled")
        val hcSync = longPreferencesKey("hc_last_sync")
        val vacation = longPreferencesKey("vacation_until")
        val home = booleanPreferencesKey("home_mode")
        val seed = intPreferencesKey("seed_version")
        val screenOn = booleanPreferencesKey("keep_screen_on")
        val minutes = intPreferencesKey("preferred_minutes")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            activeProfileId = p[K.profile] ?: 0,
            themeMode = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColor = p[K.dynamic] ?: false,
            notifications = p[K.notifications] ?: true,
            reminderEnabled = p[K.reminder] ?: false,
            reminderHour = p[K.reminderHour] ?: 18,
            reminderMinute = p[K.reminderMinute] ?: 0,
            restVibration = p[K.vibration] ?: true,
            restSound = p[K.sound] ?: false,
            coachProvider = p[K.provider]?.let { runCatching { CoachProvider.valueOf(it) }.getOrNull() } ?: CoachProvider.NONE,
            coachModel = p[K.model] ?: "",
            coachConsent = p[K.coachConsent] ?: false,
            offConsent = p[K.offConsent] ?: false,
            healthConnectEnabled = p[K.hc] ?: false,
            healthConnectLastSync = p[K.hcSync] ?: 0,
            vacationUntilEpochDay = p[K.vacation] ?: 0,
            homeMode = p[K.home] ?: false,
            seedVersion = p[K.seed] ?: 0,
            keepScreenOn = p[K.screenOn] ?: true,
            preferredMinutes = p[K.minutes] ?: 0,
        )
    }

    suspend fun current(): AppSettings = flow.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val cur = AppSettings(
                activeProfileId = p[K.profile] ?: 0,
                themeMode = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                dynamicColor = p[K.dynamic] ?: false, notifications = p[K.notifications] ?: true,
                reminderEnabled = p[K.reminder] ?: false, reminderHour = p[K.reminderHour] ?: 18, reminderMinute = p[K.reminderMinute] ?: 0,
                restVibration = p[K.vibration] ?: true, restSound = p[K.sound] ?: false,
                coachProvider = p[K.provider]?.let { runCatching { CoachProvider.valueOf(it) }.getOrNull() } ?: CoachProvider.NONE,
                coachModel = p[K.model] ?: "", coachConsent = p[K.coachConsent] ?: false, offConsent = p[K.offConsent] ?: false,
                healthConnectEnabled = p[K.hc] ?: false, healthConnectLastSync = p[K.hcSync] ?: 0,
                vacationUntilEpochDay = p[K.vacation] ?: 0, homeMode = p[K.home] ?: false, seedVersion = p[K.seed] ?: 0,
                keepScreenOn = p[K.screenOn] ?: true, preferredMinutes = p[K.minutes] ?: 0,
            )
            val n = transform(cur)
            p[K.profile] = n.activeProfileId
            p[K.theme] = n.themeMode.name
            p[K.dynamic] = n.dynamicColor
            p[K.notifications] = n.notifications
            p[K.reminder] = n.reminderEnabled
            p[K.reminderHour] = n.reminderHour.coerceIn(0, 23)
            p[K.reminderMinute] = n.reminderMinute.coerceIn(0, 59)
            p[K.vibration] = n.restVibration
            p[K.sound] = n.restSound
            p[K.provider] = n.coachProvider.name
            p[K.model] = n.coachModel.take(80)
            p[K.coachConsent] = n.coachConsent
            p[K.offConsent] = n.offConsent
            p[K.hc] = n.healthConnectEnabled
            p[K.hcSync] = n.healthConnectLastSync
            p[K.vacation] = n.vacationUntilEpochDay
            p[K.home] = n.homeMode
            p[K.seed] = n.seedVersion
            p[K.screenOn] = n.keepScreenOn
            p[K.minutes] = n.preferredMinutes.coerceIn(0, 240)
        }
    }

    suspend fun clearAll() { context.dataStore.edit { it.clear() } }
}
