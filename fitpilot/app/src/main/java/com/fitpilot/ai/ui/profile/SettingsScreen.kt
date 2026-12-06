package com.fitpilot.ai.ui.profile

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.AppSettings
import com.fitpilot.ai.data.ThemeMode
import com.fitpilot.ai.features.reminders.Reminders
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.rememberSettings
import com.fitpilot.ai.ui.theme.Spacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(nav: NavHostController) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val settings = rememberSettings()
    val scope = rememberCoroutineScope()
    var showTimePicker by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var requestForReminder by remember { mutableStateOf(false) }

    fun update(f: (AppSettings) -> AppSettings) { scope.launch { c.settings.update(f) } }

    fun enableReminder() {
        scope.launch {
            c.settings.update { it.copy(reminderEnabled = true) }
            val s = c.settings.current()
            Reminders.schedule(ctx, s.reminderHour, s.reminderMinute)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted: Boolean ->
        if (granted) {
            if (requestForReminder) enableReminder()
        } else {
            message = "Senza il permesso per le notifiche il promemoria non può essere mostrato. Puoi concederlo dalle impostazioni di sistema dell'app."
        }
    }

    fun hasNotificationPermission(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    Scaffold(topBar = { AppTopBar("Impostazioni", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                SectionCard(title = "Aspetto") {
                    Text("Tema", style = MaterialTheme.typography.titleSmall)
                    SegmentedChoice(ThemeMode.entries.map { it.labelIt }, settings.themeMode.ordinal, { i -> update { it.copy(themeMode = ThemeMode.entries[i]) } })
                    if (Build.VERSION.SDK_INT >= 31) {
                        SettingSwitch("Colori dinamici", "Usa i colori dello sfondo del dispositivo (Android 12 e successivi).", settings.dynamicColor) { on ->
                            update { it.copy(dynamicColor = on) }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Allenamento") {
                    SettingSwitch("Vibrazione a fine recupero", null, settings.restVibration) { on -> update { it.copy(restVibration = on) } }
                    SettingSwitch("Suono a fine recupero", null, settings.restSound) { on -> update { it.copy(restSound = on) } }
                    SettingSwitch("Schermo sempre acceso durante l'allenamento", "Evita che lo schermo si spenga mentre registri le serie.", settings.keepScreenOn) { on ->
                        update { it.copy(keepScreenOn = on) }
                    }
                }
            }
            item {
                SectionCard(title = "Notifiche") {
                    SettingSwitch("Notifiche dell'app", "Avvisi di fine recupero e promemoria. La notifica dell'allenamento in corso resta sempre visibile.", settings.notifications) { on ->
                        update { it.copy(notifications = on) }
                        if (on && !hasNotificationPermission() && Build.VERSION.SDK_INT >= 33) {
                            requestForReminder = false
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    SettingSwitch(
                        "Promemoria allenamento",
                        "Una notifica all'orario scelto nei giorni in cui è previsto un allenamento non ancora svolto.",
                        settings.reminderEnabled,
                    ) { on ->
                        if (on) {
                            if (!settings.notifications) update { it.copy(notifications = true) }
                            if (hasNotificationPermission()) enableReminder()
                            else if (Build.VERSION.SDK_INT >= 33) {
                                requestForReminder = true
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            update { it.copy(reminderEnabled = false) }
                            Reminders.cancel(ctx)
                        }
                    }
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Orario: " + String.format(ItLocale, "%02d:%02d", settings.reminderHour, settings.reminderMinute),
                            style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cambia orario") }
                    }
                    if (settings.reminderEnabled && !hasNotificationPermission()) {
                        InfoBanner("Le notifiche sono bloccate dal sistema: il promemoria non verrà mostrato finché non concedi il permesso.", BannerTone.WARNING)
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val state = rememberTimePickerState(initialHour = settings.reminderHour, initialMinute = settings.reminderMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Orario del promemoria") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    showTimePicker = false
                    val h = state.hour; val m = state.minute
                    scope.launch {
                        c.settings.update { it.copy(reminderHour = h, reminderMinute = m) }
                        if (c.settings.current().reminderEnabled) Reminders.schedule(ctx, h, m)
                    }
                }) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Annulla") } },
        )
    }

    message?.let { m ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(m) }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(Spacing.s))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
