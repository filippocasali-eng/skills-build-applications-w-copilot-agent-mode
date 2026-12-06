package com.fitpilot.ai.ui.profile

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.CoachProvider
import com.fitpilot.ai.features.security.SecretStore
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.rememberSettings
import com.fitpilot.ai.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CoachSettingsScreen(nav: NavHostController) {
    val c = rememberContainer()
    val settings = rememberSettings()
    val scope = rememberCoroutineScope()
    val provider = settings.coachProvider
    var model by remember(provider) { mutableStateOf(settings.coachModel.ifBlank { provider.defaultModel }) }
    var keyInput by remember(provider) { mutableStateOf("") }
    var keyRefresh by remember { mutableStateOf(0) }
    val hasKey by produceState(false, provider, keyRefresh) {
        value = provider != CoachProvider.NONE && withContext(Dispatchers.IO) { c.secrets.has(SecretStore.apiKeyName(provider.name)) }
    }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmConsent by remember { mutableStateOf(false) }

    Scaffold(topBar = { AppTopBar("Coach AI esterno", onBack = { nav.back() }) }) { padding ->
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
                    "Il coach locale funziona sempre, offline e senza inviare dati. Un fornitore di AI esterno è facoltativo: " +
                        "viene usato solo se scegli un fornitore, salvi una tua chiave API e dai il consenso esplicito qui sotto.",
                )
            }
            item {
                SectionCard(title = "Fornitore") {
                    CoachProvider.entries.forEach { p ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.RadioButton) {
                                if (p != provider) scope.launch {
                                    // A different provider means a different recipient: consent must be given again.
                                    c.settings.update { it.copy(coachProvider = p, coachModel = p.defaultModel, coachConsent = false) }
                                }
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = p == provider, onClick = null)
                            Spacer(Modifier.width(Spacing.s))
                            Column {
                                Text(p.labelIt, style = MaterialTheme.typography.bodyLarge)
                                if (p.host.isNotEmpty()) Text(p.host, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if (provider != CoachProvider.NONE) {
                item {
                    SectionCard(title = "Modello") {
                        OutlinedTextField(model, { model = it.take(80) }, label = { Text("Nome del modello") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                            supportingText = { Text("Predefinito: ${provider.defaultModel}") })
                        FlowRowCompat {
                            OutlinedButton(onClick = {
                                val m = model.trim()
                                scope.launch { c.settings.update { it.copy(coachModel = m) }; message = "Modello salvato." }
                            }, enabled = model.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)) { Text("Salva modello") }
                            TextButton(onClick = { model = provider.defaultModel; scope.launch { c.settings.update { it.copy(coachModel = provider.defaultModel) } } },
                                modifier = Modifier.heightIn(min = 48.dp)) { Text("Ripristina predefinito") }
                        }
                    }
                }
                item {
                    SectionCard(title = "Chiave API") {
                        Text(
                            if (hasKey) "Chiave salvata sul dispositivo (cifrata con il Keystore di Android)." else "Nessuna chiave salvata.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedTextField(
                            keyInput, { keyInput = it.trim().take(300) },
                            label = { Text(if (hasKey) "Sostituisci chiave API" else "Chiave API") },
                            singleLine = true, visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "La chiave è tua: la crei sul sito del fornitore e l'uso può avere un costo a tuo carico. " +
                                "Viene inviata solo a ${provider.host}, non è inclusa nei backup e non viene mai registrata nei log.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        FlowRowCompat {
                            Button(onClick = {
                                val k = keyInput
                                scope.launch {
                                    val ok = runCatching { withContext(Dispatchers.IO) { c.secrets.put(SecretStore.apiKeyName(provider.name), k) } }.isSuccess
                                    keyInput = ""
                                    keyRefresh++
                                    message = if (ok) "Chiave salvata." else "Impossibile salvare la chiave su questo dispositivo."
                                }
                            }, enabled = keyInput.length >= 8, modifier = Modifier.heightIn(min = 48.dp)) { Text("Salva chiave") }
                            if (hasKey) OutlinedButton(onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { c.secrets.remove(SecretStore.apiKeyName(provider.name)) }
                                    keyRefresh++
                                    message = "Chiave rimossa."
                                }
                            }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Rimuovi chiave") }
                        }
                    }
                }
                item {
                    SectionCard(title = "Consenso all'invio dei dati") {
                        Text("Cosa viene inviato a ${provider.labelIt} (${provider.host}) a ogni domanda:", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "• la tua domanda;\n• un contesto ridotto: obiettivo principale, livello di esperienza, allenamento di oggi (esercizi, serie, ripetizioni, carichi consigliati), " +
                                "stima del recupero, tendenze (numero di allenamenti, miglioramenti, stalli, muscoli trascurati, variazione settimanale di peso e girovita) " +
                                "e il riepilogo nutrizionale di oggi, se presente.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text("Cosa NON viene inviato:", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "• nome, età, foto, storico delle misure corporee, dati di Health Connect;\n" +
                                "• le domande su dolore e sicurezza, che ricevono sempre la risposta del coach locale.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Ai dati inviati si applicano i termini e l'informativa privacy del fornitore. Puoi revocare il consenso in qualsiasi momento: " +
                                "da quel momento il coach esterno non verrà più contattato. Senza consenso il coach esterno non viene mai chiamato.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Acconsento all'invio a ${provider.host}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Switch(checked = settings.coachConsent, onCheckedChange = { on ->
                                if (on) {
                                    confirmConsent = true
                                } else {
                                    scope.launch { c.settings.update { it.copy(coachConsent = false) } }
                                }
                            })
                        }
                        if (settings.coachConsent && !hasKey) InfoBanner("Consenso attivo ma nessuna chiave salvata: risponderà il coach locale.", BannerTone.WARNING)
                        Text(
                            if (settings.coachConsent) "Stato: consenso attivo." else "Stato: consenso non dato, il coach esterno non viene usato.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }

    if (confirmConsent) ConfirmDialog(
        title = "Confermi il consenso?",
        text = "Le tue domande e il contesto ridotto descritto in questa pagina verranno inviati a ${provider.host} (${provider.labelIt}) " +
            "quando usi il coach AI esterno. Potrai revocare il consenso in qualsiasi momento.",
        confirm = "Acconsento",
        onConfirm = {
            confirmConsent = false
            val p = provider
            scope.launch { c.settings.update { if (it.coachProvider == p && p != CoachProvider.NONE) it.copy(coachConsent = true) else it } }
        },
        onDismiss = { confirmConsent = false },
    )

    message?.let { m ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(m) }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
}
