package com.fitpilot.ai.ui.profile

import com.fitpilot.ai.ui.media.AI_ATTRIBUTION
import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import com.fitpilot.ai.BuildConfig
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.BannerTone
import com.fitpilot.ai.ui.components.InfoBanner
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.theme.Spacing

private data class InfoSection(val title: String, val body: String)

private val PRIVACY = listOf(
    InfoSection(
        "In breve",
        "FitPilot AI funziona in locale: tutti i tuoi dati (profilo, allenamenti, misure, foto, nutrizione, check-in) sono salvati solo sul tuo " +
            "dispositivo, nello spazio privato dell'app. Non serve un account, non ci sono pubblicità, strumenti di tracciamento o analisi " +
            "di terze parti e i tuoi dati non vengono venduti né condivisi.",
    ),
    InfoSection(
        "Connessioni di rete facoltative",
        "L'app usa Internet solo per due funzioni facoltative, ciascuna attiva solo dopo il tuo consenso:\n" +
            "• Open Food Facts: quando scansioni un codice a barre e il prodotto non è già salvato, il solo codice a barre viene inviato a " +
            "world.openfoodfacts.org per recuperare i valori nutrizionali. Senza consenso la ricerca online non avviene.\n" +
            "• Coach AI esterno: solo se scegli un fornitore, inserisci una tua chiave API e dai il consenso, la domanda e un contesto ridotto " +
            "(obiettivo, esperienza, allenamento di oggi, recupero, tendenze; mai nome, età, foto, storico delle misure o dati di Health Connect) " +
            "vengono inviati al fornitore scelto. Si applicano i termini del fornitore. Il consenso è revocabile in qualsiasi momento.\n" +
            "Health Connect non usa la rete: lo scambio di dati avviene sul dispositivo.",
    ),
    InfoSection(
        "Permessi utilizzati",
        "• Fotocamera: per leggere i codici a barre degli alimenti e scattare le foto dei progressi; richiesta solo quando usi queste funzioni.\n" +
            "• Notifiche: per l'allenamento in corso, la fine del recupero e il promemoria facoltativo.\n" +
            "• Vibrazione, servizio in primo piano e blocco di attivazione: per un timer di recupero affidabile anche a schermo spento.\n" +
            "• Health Connect (peso, massa grassa, passi, sonno, allenamenti, frequenza cardiaca, distanza): solo se colleghi Health Connect " +
            "e solo per i tipi di dati che autorizzi; puoi revocarli in qualsiasi momento.\n" +
            "• Internet: solo per le due funzioni facoltative descritte sopra.",
    ),
    InfoSection(
        "Chiavi API",
        "La chiave del fornitore AI è cifrata con una chiave conservata nel Keystore di Android, non viene inclusa nei backup e non viene mai " +
            "scritta nei log.",
    ),
    InfoSection(
        "Backup",
        "Il backup automatico di Android è disattivato per questa app. Puoi creare tu un file di backup, facoltativamente protetto da password " +
            "(cifratura AES-256), e salvarlo dove preferisci. Consensi e chiavi API non sono inclusi nel backup.",
    ),
    InfoSection(
        "Eliminazione dei dati",
        "Da Profilo › Backup ed esportazione › Elimina tutti i dati puoi cancellare in modo definitivo tutti i dati dell'app. Anche la " +
            "disinstallazione dell'app elimina tutti i dati salvati sul dispositivo. I dati già importati da Health Connect restano anche in " +
            "Health Connect, che li gestisce separatamente.",
    ),
    InfoSection(
        "Salute",
        "FitPilot AI non è un dispositivo medico e non fornisce diagnosi. Le indicazioni su allenamento e nutrizione sono generali: in caso di " +
            "dolore, malattie o dubbi rivolgiti a un medico o a un professionista sanitario.",
    ),
)

private val LICENSES = listOf(
    InfoSection(
        "Componenti open source",
        "• Android Jetpack / AndroidX (Compose, Material 3, Navigation, Lifecycle, Room, WorkManager, DataStore, CameraX, Health Connect client, " +
            "Core, Activity): Apache License 2.0.\n" +
            "• Kotlin, kotlinx.coroutines, kotlinx.serialization: Apache License 2.0.\n" +
            "• ZXing (lettura dei codici a barre): Apache License 2.0.\n" +
            "• Lucide (icone): ISC License, © Lucide Contributors (testo in assets/third_party/LUCIDE_LICENSE.txt).",
    ),
    InfoSection(
        "Dati nutrizionali",
        "Dati nutrizionali di riferimento: U.S. Department of Agriculture, Agricultural Research Service, FoodData Central (CC0); " +
            "CREA – Centro di ricerca Alimenti e Nutrizione, Tabelle di composizione degli alimenti. " +
            "Valori per 100 g di parte edibile, talvolta arrotondati: sono indicativi.",
    ),
    InfoSection(
        "Prodotti confezionati (scansione barcode)",
        "© Open Food Facts contributors, database disponibile con licenza Open Database License (ODbL), contenuti con Database Contents " +
            "License (DbCL), immagini CC BY-SA. I dati sono inseriti da volontari e forniti senza garanzia di accuratezza: puoi correggerli " +
            "localmente.",
    ),
    InfoSection(
        "Esercizi",
        "Le descrizioni degli esercizi sono testi originali di FitPilot AI basati sulla tecnica esecutiva standard (riferimento generale: " +
            "NSCA, Essentials of Strength Training and Conditioning).",
    ),
    InfoSection(
        "Immagini degli esercizi",
        "Exercise data by RepDB (repdb.co). Le immagini \"Posizione A / Posizione B\" sono incluse nell'app e funzionano offline; sono " +
            "mostrate solo per gli esercizi la cui corrispondenza è stata controllata. Il dataset RepDB non viene ridistribuito. " +
            "Alcuni esercizi hanno illustrazioni generate con IA tramite OpenAI per FitPilot (2026), segnate «$AI_ATTRIBUTION»: " +
            "sono disegni, non foto, e non sostituiscono la descrizione dei passaggi. Per gli altri esercizi FitPilot mostra la descrizione testuale.",
    ),
)

@Composable
fun PrivacyScreen(nav: NavHostController) {
    Scaffold(topBar = { AppTopBar("Privacy", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item { Text("Informativa sulla privacy", style = MaterialTheme.typography.headlineSmall) }
            items(PRIVACY) { s -> SectionCard(title = s.title) { Text(s.body, style = MaterialTheme.typography.bodyMedium) } }
        }
    }
}

@Composable
fun AboutScreen(nav: NavHostController) {
    Scaffold(topBar = { AppTopBar("Informazioni e licenze", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                SectionCard(title = "FitPilot AI") {
                    Text("Versione ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodyLarge)
                    Text("Allenamento, progressi e nutrizione in locale, senza account.", style = MaterialTheme.typography.bodyMedium)
                }
            }
            item {
                InfoBanner(
                    "FitPilot AI non fornisce consulenza medica, diagnosi o terapie e non sostituisce un medico, un fisioterapista o un " +
                        "nutrizionista. Consulta un professionista prima di iniziare un programma se hai condizioni di salute particolari.",
                    BannerTone.WARNING,
                )
            }
            items(LICENSES) { s -> SectionCard(title = s.title) { Text(s.body, style = MaterialTheme.typography.bodyMedium) } }
        }
    }
}
