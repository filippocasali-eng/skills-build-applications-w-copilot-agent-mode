# FitPilot AI — Regole di sicurezza

FitPilot non è un dispositivo medico e non fa diagnosi. Le regole seguenti sono implementate in
`engine/src/main/kotlin/com/fitpilot/engine/safety/SafetyEngine.kt` (più i punti indicati) e coperte da test automatici
(`engine/src/test/.../TrainingAndSafetyTest.kt`, `ProgressionEngineTest.kt`).

| ID | Condizione | Effetto | Dove |
|---|---|---|---|
| S1 | Limitazione del profilo lieve | Evitati gli esercizi con stress alto (≥2) sulla zona | SafetyEngine |
| S2 | Limitazione moderata/importante | Evitato qualunque stress (≥1) sulla zona | SafetyEngine |
| S3 | Dolore ≥ 7/10, notturno, con debolezza/formicolio, gonfiore/trauma o da ≥ 14 giorni | Zona bloccata + invito a rivolgersi a un professionista sanitario | SafetyEngine |
| S4 | Dolore 4–6 | Nessuno stress sulla zona | SafetyEngine |
| S5 | Dolore 1–3 | Evitato lo stress alto sulla zona | SafetyEngine |
| S6 | Dolore al petto, svenimento/capogiri, fiato corto insolito | Nessun allenamento consigliato; messaggio con numero di emergenza 112 | SafetyEngine |
| S7 | Febbre/malattia | Nessun allenamento consigliato | SafetyEngine |
| S8 | Zona con restrizione | Carichi degli esercizi collegati congelati (nessun aumento) | SafetyAssessment.freezesProgression, ProgressionEngine |
| S9 | Serie registrata con dolore | Carico −10% alla prossima seduta (HOLD_PAIN) | ProgressionEngine |
| S10 | Nessuno storico | Calibrazione prudente, nessun carico dedotto da sesso/età/peso | ProgressionEngine |
| S11 | Pausa > 14 giorni | Rientro con carichi ridotti (×0.9/0.8/0.7) | ProgressionEngine |
| S12 | Fatica elevata | Volume ×0.7, RIR +1, nessun aumento | RecoveryEngine |
| S13 | Sostituzione per dolore | Solo alternative senza stress sulla zona | SwapEngine |
| S14 | Domande sul dolore al coach | Risposta locale prudente, mai inoltrata al modello generativo | CoachService |
| S15 | Azioni proposte dal coach generativo | Whitelist + validazione + conferma dell'utente | GenerativeGuard |
| S16 | Nutrizione | Mai sotto max(BMR, 1500/1200 kcal); deficit ≤ 0,75% peso/settimana; nessuna restrizione estrema | NutritionEngine |
| S17 | Valori inseriti | Intervalli plausibili (peso 35–250 kg, carichi 0–1000 kg, ripetizioni 0–500, ecc.) | WorkoutManager, repository |

Formulazioni: l'app usa "sconsigliato", "prudenza", "rivolgiti a un professionista sanitario"; non usa nomi di patologie
né prescrive terapie o esercizi riabilitativi.
