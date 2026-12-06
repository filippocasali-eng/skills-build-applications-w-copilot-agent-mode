# Registro decisioni (ADR sintetici)

| # | Decisione | Motivazione | Alternative scartate |
|---|---|---|---|
| D1 | App nativa Kotlin + Compose + Material 3 | Requisito; prestazioni e integrazione di sistema | PWA, Flutter |
| D2 | Motore in modulo Kotlin puro separato | Testabilità senza emulatore, determinismo, copertura misurabile | Logica nei ViewModel |
| D3 | DI manuale (`AppContainer`) | Grafo piccolo; niente annotation processing aggiuntivo, build più rapida e prevedibile | Hilt/Koin |
| D4 | Room + DataStore, tutto locale | Privacy by design, funziona offline | Backend cloud |
| D5 | Build Android in GitHub Actions | L'ambiente di sviluppo blocca dl.google.com (Maven Google); la CI ha accesso completo | Build locale |
| D6 | APK firmato **localmente** con chiave dedicata (apksig, schema v2) | La chiave privata non deve mai stare nella CI di un repository pubblico | Firma in CI con secrets |
| D7 | Preset personale iniettato solo nell'APK finale | I dati personali non entrano nel repository pubblico né nei test | Preset nel codice |
| D8 | Coach locale deterministico come base, generativo opzionale | Funziona sempre e offline; il generativo richiede chiave dell'utente e consenso esplicito; domande su dolore sempre gestite localmente | Solo LLM |
| D9 | Open Food Facts solo con consenso e cache locale | Licenza ODbL rispettata, minimizzazione rete | Scraping di app proprietarie (vietato) |
| D10 | Backup ZIP con manifest + SHA-256, cifratura opzionale PBKDF2 (210k)/AES-GCM | Integrità verificabile, portabilità, protezione su richiesta; consensi azzerati nel backup | Backup Android automatico (disattivato per dati sensibili) |
| D11 | Foreground service `specialUse` per il timer | Timer di recupero affidabile a schermo spento; notifica con azioni | AlarmManager esatto (permesso restrittivo) |
| D12 | Solo `material-icons-core` | Riduce dimensione APK | material-icons-extended |
| D13 | Pittogrammi e mappa muscolare vettoriali generati | Nessuna immagine/video inventato o di terzi | Immagini scaricate |
| D14 | Evitato `LocalDate.ofInstant` (API 34) | minSdk 26 senza desugaring | Abilitare desugaring |
