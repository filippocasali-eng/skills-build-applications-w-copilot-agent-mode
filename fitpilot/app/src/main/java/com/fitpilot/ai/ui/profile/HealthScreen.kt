package com.fitpilot.ai.ui.profile

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.navigation.NavHostController
import com.fitpilot.ai.features.health.HcAvailability
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.rememberSettings
import com.fitpilot.ai.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val HC_PACKAGE = "com.google.android.apps.healthdata"

/** Italian labels for every permission requested by HealthConnectManager. */
private fun permissionLabels(): List<Pair<String, String>> = listOf(
    HealthPermission.getReadPermission(WeightRecord::class) to "Peso (lettura)",
    HealthPermission.getReadPermission(BodyFatRecord::class) to "Massa grassa (lettura)",
    HealthPermission.getReadPermission(StepsRecord::class) to "Passi (lettura)",
    HealthPermission.getReadPermission(SleepSessionRecord::class) to "Sonno (lettura)",
    HealthPermission.getReadPermission(ExerciseSessionRecord::class) to "Allenamenti (lettura)",
    HealthPermission.getReadPermission(HeartRateRecord::class) to "Frequenza cardiaca (lettura)",
    HealthPermission.getReadPermission(DistanceRecord::class) to "Distanza (lettura)",
    HealthPermission.getWritePermission(WeightRecord::class) to "Peso (scrittura)",
    HealthPermission.getWritePermission(ExerciseSessionRecord::class) to "Allenamenti (scrittura)",
)

private fun openPlayStore(ctx: Context) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$HC_PACKAGE")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$HC_PACKAGE")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            // No store and no browser: nothing else can be opened.
        }
    }
}

@Composable
fun HealthScreen(nav: NavHostController) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val pid = rememberActivePid()
    val settings = rememberSettings()
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableStateOf(0) }
    val availability = remember(refresh) { c.health.availability() }
    val granted by produceState<Set<String>?>(null, refresh) { value = c.health.granted() }
    var syncing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    val labels = remember { permissionLabels() }

    val launcher = rememberLauncherForActivityResult(c.health.permissionContract()) { result: Set<String> ->
        refresh++
        if (result.isNotEmpty()) {
            scope.launch { c.settings.update { it.copy(healthConnectEnabled = true) } }
        } else {
            message = "Nessun permesso concesso. Puoi riprovare in qualsiasi momento."
        }
    }

    Scaffold(topBar = { AppTopBar("Health Connect", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                InfoBanner(
                    "Health Connect è facoltativo: FitPilot funziona completamente anche senza. I dati letti restano sul dispositivo, " +
                        "nel database dell'app, e non vengono inviati a nessun server.",
                )
            }
            when (availability) {
                HcAvailability.NOT_SUPPORTED -> item {
                    SectionCard(title = "Non disponibile") {
                        Text(
                            "Health Connect non è disponibile su questo dispositivo o su questa versione di Android. " +
                                "Puoi continuare a inserire peso e misure manualmente in Progressi.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                HcAvailability.NEEDS_UPDATE -> item {
                    SectionCard(title = "Installa o aggiorna Health Connect") {
                        Text("Per collegare FitPilot serve l'app Health Connect aggiornata dal Play Store.", style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = { openPlayStore(ctx) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Apri il Play Store") }
                        OutlinedButton(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Ho aggiornato, ricontrolla") }
                    }
                }
                HcAvailability.AVAILABLE -> {
                    item {
                        SectionCard(title = "Permessi") {
                            val g = granted
                            if (g == null) LoadingBox("Verifica dei permessi…")
                            else {
                                Text(
                                    if (g.isEmpty()) "Nessun permesso concesso." else "Permessi concessi: ${labels.count { it.first in g }} su ${labels.size}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                labels.forEach { (perm, label) ->
                                    val ok = perm in g
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(if (ok) Icons.Filled.CheckCircle else Icons.Filled.Close, contentDescription = null,
                                            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.width(Spacing.s))
                                        Text("$label: ${if (ok) "concesso" else "non concesso"}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                Button(onClick = { launcher.launch(c.health.allPermissions) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                    Text(if (g.isEmpty()) "Collega Health Connect" else "Gestisci permessi")
                                }
                                Text("Puoi concedere solo i tipi di dati che preferisci: ogni tipo viene letto solo se autorizzato.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    item {
                        SectionCard(title = "Sincronizzazione") {
                            Text(
                                if (settings.healthConnectLastSync > 0) "Ultima sincronizzazione: " + Instant.ofEpochMilli(settings.healthConnectLastSync)
                                    .atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", ItLocale))
                                else "Mai sincronizzato.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text("La prima sincronizzazione importa gli ultimi 30 giorni; le successive solo i dati nuovi.", style = MaterialTheme.typography.bodySmall)
                            if (syncing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    syncing = true
                                    scope.launch {
                                        message = runCatching { c.health.sync(pid) }.fold({ it.summary }, { "Sincronizzazione non riuscita. Riprova più tardi." })
                                        syncing = false
                                        refresh++
                                    }
                                },
                                enabled = !syncing && !granted.isNullOrEmpty(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) { Text("Sincronizza ora") }
                            if (granted.isNullOrEmpty()) Text("Concedi almeno un permesso per sincronizzare.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (!granted.isNullOrEmpty() || settings.healthConnectEnabled) item {
                        SectionCard(title = "Disconnetti") {
                            Text(
                                "Revoca tutti i permessi concessi a FitPilot. I dati già importati restano nell'app finché non li elimini.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            OutlinedButton(onClick = { confirmDisconnect = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Disconnetti") }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Samsung Health e altre app") {
                    Text(
                        "FitPilot legge i dati solo tramite Health Connect. I dati di Samsung Health (o di altre app) arrivano a FitPilot " +
                            "solo se nelle impostazioni di Samsung Health hai attivato la condivisione con Health Connect.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }

    if (confirmDisconnect) ConfirmDialog(
        title = "Disconnettere Health Connect?",
        text = "Tutti i permessi verranno revocati e la sincronizzazione si fermerà. I dati già importati restano in FitPilot.",
        confirm = "Disconnetti", destructive = true,
        onConfirm = {
            confirmDisconnect = false
            scope.launch {
                c.health.disconnect()
                refresh++
                message = "Health Connect disconnesso."
            }
        },
        onDismiss = { confirmDisconnect = false },
    )

    message?.let { m ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(m) }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
}
