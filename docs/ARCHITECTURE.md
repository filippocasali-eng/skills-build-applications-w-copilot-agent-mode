# FitPilot AI — Architettura

## Moduli
| Modulo | Tipo | Contenuto |
|---|---|---|
| `fitpilot/engine` | Kotlin/JVM puro | Motori deterministici: generazione programma, progressione, sicurezza (S1–S17), recupero, swap, calendario/ICS, analisi e record, nutrizione/TDEE adattivo, coach locale, CSV. Nessuna dipendenza Android: testabile ovunque (Kover ≥ 85%). |
| `fitpilot/app` | Android (Compose) | UI, persistenza (Room + DataStore), servizi di sistema (foreground service, WorkManager, widget, Health Connect, Keystore), integrazioni di rete opzionali (Open Food Facts, provider generativo). |

## Livelli dell'app
```
UI (Compose, 5 tab: Oggi · Allenamenti · Progressi · Coach · Profilo)
  │  rememberContainer() / Context.container
  ▼
AppContainer (DI manuale, FitPilotApp)
  ├─ FitRepository      profili, obiettivi, programma, libreria, calendario
  ├─ WorkoutManager     sessione attiva, serie, pause, chiusura, raccomandazioni
  ├─ NutritionRepository alimenti, diario, ricette, lista spesa, barcode
  ├─ CoachService       coach locale + client generativo opzionale
  ├─ HealthConnectManager sync incrementale, scrittura peso/allenamenti
  ├─ BackupManager      backup ZIP (+AES-GCM), CSV, ICS, cancellazione totale
  ├─ SecretStore        chiavi API cifrate con Android Keystore
  └─ SettingsStore      DataStore (preferenze, consensi, profilo attivo)
  ▼
Room (24 tabelle, schema esportato in app/schemas) · DataStore · file privati (foto, backup)
```

## Flussi principali
- **Avvio**: splash finché `seedIfNeeded` non ha caricato libreria esercizi (322) e alimenti (167) dagli asset; nessun profilo → onboarding.
- **Allenamento**: `startPlannedWorkout` crea la sessione → `WorkoutService` (foreground, notifica con cronometro/recupero e azioni) → ogni serie è scritta subito su Room, quindi la sessione sopravvive a kill del processo; `MainActivity` riavvia il servizio se trova una sessione ACTIVE.
- **Progressione**: alla chiusura `ProgressionEngine` produce raccomandazioni per esercizio, salvate e mostrate nel riepilogo e nel piano successivo.
- **Sicurezza**: check-in e dolori alimentano `SafetyEngine`; regole bloccanti (es. dolore toracico) impediscono l'avvio e mostrano indicazioni.

## Navigazione
Route centralizzate in `ui/Routes.kt`; ogni area registra il proprio grafo con un'estensione `NavGraphBuilder.xxxGraph(nav)`.

## Rete
Solo su azione esplicita e con consenso: Open Food Facts (barcode), provider generativo scelto dall'utente (Anthropic/OpenAI/Gemini) con payload minimizzato senza nome. Nessuna analitica, nessun tracker.
