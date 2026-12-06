# Report test — FitPilot AI 1.1.0

Build di riferimento: GitHub Actions, **run n. 30** (commit `9993a91`), emulatore Android 14 (API 34, Pixel 6, 1080×2400).
Dati di test sintetici ("Utente Test"): nessun dato personale reale nei test.

| Suite | Esito | Dettaglio |
|---|---|---|
| Unit test motore + app (JVM/Robolectric) | **PASS** | 109 test, 0 fallimenti, 0 errori; copertura righe del motore (Kover) **97,3%** |
| Lint Android | PASS (non bloccante) | report in `reports.zip` della release CI |
| E2E `EndToEndTest` | **PASS** | onboarding (con verifica che il livello scelto sia salvato) → avvio → 2 serie → recupero → fine → riepilogo → 5 tab → ricreazione activity con ripresa della sessione |
| `UiTour` (screenshot chiaro/scuro) | **PASS** | 41 schermate in `screenshots/1.1.0/` |
| `UsabilityMetricsTest` | **PASS** | tutti gli obiettivi misurati rispettati (tabella sotto) |
| Avvio a freddo release | **PASS** | 5 misure `am start -W`: 1199 / 1221 / 1286 / 1175 / 1144 ms (mediana **1199 ms**) |
| Smoke test release | **PASS** | installazione, avvio a freddo 1753 ms, nessun crash |
| APK finale firmato | **PASS** | firma v2 valida, `com.fitpilot.ai` 1.1.0 (10100), minSdk 26, target 35, non debuggable, `allowBackup=false`; **certificato identico alla 1.0.0** (SHA-256 `6D:B8:…:5F:6A`) |

## Usabilità misurata (non dichiarata): `UsabilityMetricsTest`, run 30

| Obiettivo | Misurato | Target |
|---|---|---|
| Avvio allenamento da Oggi (visibile senza scorrere) | **1 tap** | ≤ 1 |
| Registrare una serie (valori precompilati: 20 kg × 8) | **1 tap** | ≤ 1 |
| Timer di recupero dopo la serie | **0 tap** (automatico) | 0 |
| Prestazione precedente in palestra | **0 tap** (colonna "Precedente") | ≤ 1 |
| Cambia esercizio | **1 tap** | ≤ 1 |
| 14 funzioni principali (check-in, calendario, nutrizione, programma, coach, storico, libreria, progressi, record, corpo, mappa muscolare, impostazioni, backup, palestre) | **1–2 tap** ciascuna | ≤ 3 |
| Pulsante Serie completata attivo dopo l'apertura | 6 ms | — |
| Area di tocco ≥ 48 dp senza conflitti, su 17 schermate visitate | **0 conflitti** | 0 |

Note sul metodo:
- I tap sono contati dal test: lo scorrimento non conta come tap.
- L'audit dei target applica la regola Compose (area minima 48 dp centrata sull'elemento): un conflitto è un'area di tocco
  che si sovrappone a un altro elemento toccabile dello stesso livello.
- Il primo passaggio dell'audit (run 29) ha trovato **20 conflitti**, tra cui un difetto reale: il "+" dello stepper era
  tagliato a 29 dp. Sono stati corretti prima del rilascio.

## Persistenza e assenza di perdita dati
- Schema del database invariato dalla 1.0.0: l'aggiornamento non richiede migrazioni.
- Firma identica alla 1.0.0: l'aggiornamento avviene sopra l'installazione esistente, senza disinstallare.
- Ogni serie è scritta subito su Room. La fine allenamento viene salvata nello scope dell'applicazione e sopravvive
  all'uscita dalla schermata. Il test E2E verifica la ripresa della sessione dopo la ricreazione dell'activity.
- Annulla dopo una serie e dopo un'eliminazione: snackbar con ripristino dello stesso record.

## Difetti trovati dai test e dalle revisioni, corretti nella 1.1.0
1. Onboarding: toccare il testo di un'opzione non la selezionava (reagiva solo il cerchio): la scelta "Intermedio" non veniva salvata.
2. Serie registrata a 1 kg se si toccava prima del caricamento dei dati: il pulsante ora si attiva solo dopo il caricamento (6 ms misurati).
3. Stepper con pulsante "+" tagliato su schermi da 412 dp.
4. Possibile doppia seduta con doppio tocco su Inizia: avvio ora atomico (mutex + transazione).
5. "Fine" non raggiungibile dopo l'aggiunta della mappa muscolare al riepilogo: spostato in una barra fissa.
6. Flow Room ricreati a ogni ricomposizione in Oggi e in palestra.
7. Bersagli piccoli: chip dei minuti, righe del programma, righe espandibili e icona dettagli portati a ≥ 48 dp.

## Non testato
Vedi `KNOWN_ISSUES.md`.
