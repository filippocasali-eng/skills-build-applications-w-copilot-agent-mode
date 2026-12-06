# Report test — FitPilot AI 1.0.0

Build di riferimento: GitHub Actions, run n. 19 (commit `2fc738d`), emulatore Android 14 (API 34, Pixel 6). Dati di test sintetici ("Utente Test").

| Suite | Esito | Dettaglio |
|---|---|---|
| Motore (JVM) | **PASS** | 104 test, 0 fallimenti; gate di copertura Kover ≥ 85% superato (~97%) |
| App unit test (Robolectric) | **PASS** | scenario dati completo: seed 322 esercizi / 167 alimenti, profilo, piano, sessione, CSV, ICS, backup in chiaro e cifrato, password errata, file manomesso, cancellazione totale, ripristino; crittografia, parser Open Food Facts, minimizzazione dati coach |
| Lint Android | PASS (non bloccante) | report in `reports.zip` della release CI |
| E2E su emulatore `EndToEndTest` | **PASS** | onboarding → avvio allenamento → modalità palestra → 2 serie con recupero saltato → fine → riepilogo → 5 tab → ricreazione activity con ripresa della sessione attiva |
| `ScreenshotTour` | PARZIALE | screenshot di onboarding, Oggi e check-in; alcuni passaggi del tour falliscono per sincronizzazione del test (animazione "indietro"), non per crash dell'app |
| Smoke test release firmata | **PASS** | installazione, avvio a freddo (~1,9 s), processo attivo, nessun crash |
| Verifica APK finale | **PASS** | firma v2 valida, `com.fitpilot.ai` 1.0.0 (10000), minSdk 26, target 35, non debuggable, non testOnly, `allowBackup=false` |

## Difetti trovati dai test e corretti prima del rilascio
1. Onboarding: l'attivazione del profilo annullava la generazione del programma ("Nessun programma attivo").
2. Avvio allenamento: lettura di `SavedStateHandle` durante la composizione → crash.
3. Navigazione eseguita fuori dal thread principale dopo una transazione Room → crash.
4. `FlowRow` sostituito da un layout proprio (crash di misura su nodo staccato).
5. Ripristino backup ed eliminazione dati: `clearAllTables` sul thread principale → crash.
6. `LocalDate.ofInstant` (solo API 34) → crash su Android 8–13.
7. Timer della modalità palestra spostato fuori dal clock di composizione.
8. Selezione esercizi: in palestra attrezzata preferiti i fondamentali con carico progressivo invece di elastici.

## Non testato
Vedi `KNOWN_ISSUES.md`: dispositivo fisico Samsung, Health Connect reale, fotocamera/scanner, coach generativo con chiave reale, widget.
