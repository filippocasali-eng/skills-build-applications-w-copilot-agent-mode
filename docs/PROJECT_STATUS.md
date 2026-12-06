# FitPilot AI — Stato del progetto (per riprendere il lavoro)

Ultimo aggiornamento: 2026-12-06.

## Struttura
- `fitpilot/engine`: logica pura Kotlin (allenamento, progressione, sicurezza, recupero, calendario, analisi, nutrizione,
  coach, CSV). `./gradlew :engine:test :engine:koverVerify` funziona anche senza Android SDK (root `build-engine.gradle.kts`).
- `fitpilot/app`: app Android (Compose, Room, DataStore, WorkManager, Health Connect, CameraX+ZXing). Compilabile solo con
  Android SDK: nell'ambiente di sviluppo il dominio dl.google.com è bloccato, quindi la build avviene in GitHub Actions
  (`.github/workflows/fitpilot-android.yml`), che pubblica APK non firmato, report e screenshot in una release **draft**.
- Dati personali preimpostati: `fitpilot/personal/` e `app/src/main/assets/profile_preset.json` sono in `.gitignore`;
  vengono iniettati solo localmente nell'APK finale prima della firma.
- Firma: keystore dedicato in `fitpilot/signing/` (ignorato da git), mai nella CI pubblica.

## Fatto
- Motore + 104 test (copertura ~97%), database 322 esercizi e 167 alimenti, documenti di ricerca e scienza.
- Livello dati app, servizi (timer in primo piano, widget, backup cifrato, Health Connect, Open Food Facts con consenso,
  coach locale + generativo opzionale), UI Compose a 5 sezioni (in parte scritta da sotto-agenti).

## Da fare / verificare
- Prima build CI: correggere errori di compilazione leggendo i log (`gh api repos/<repo>/actions/jobs/<id>/logs`).
- Test E2E su emulatore, screenshot, firma locale, iniezione preset, dist/.
- Documenti di consegna in `dist/` e matrice `REQUIREMENTS_TRACEABILITY.md`.
