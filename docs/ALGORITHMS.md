# FitPilot AI — Algoritmi

Tutti gli algoritmi sono deterministici, offline e implementati nel modulo `fitpilot/engine` (Kotlin puro, testato con JUnit,
copertura di riga ≥ 85% verificata da Kover). Le basi scientifiche e le etichette EVIDENZA / EURISTICA / CONFIG sono in
`TRAINING_SCIENCE.md`; le regole di sicurezza in `SAFETY_RULES.md`. I valori numerici qui sotto sono quelli del codice.

## 1. Generazione del programma (`training/TrainingEngine.kt`)
- **Split** (`chooseSplit`): obiettivo Mobilità → MOBILITY; senza bilanciere/macchine/cavi → HOME o TRAVEL; rientro → Full body;
  ≤3 giorni → Full body; 4 giorni → Upper/Lower (Forza+non principiante → STRENGTH_FOCUS); 5 → Upper/Lower (principiante) o
  PPL+Upper/Lower; 6 → PPL (principiante: Upper/Lower). Sovrascrivibile dall'utente.
- **Volume settimanale per muscolo** (`weeklySetTarget`): principiante 8–12, intermedio 10–16, avanzato 12–20 serie allenanti,
  moltiplicate per il fattore obiettivo (`volumeFactor`: media pesata 3/2/1 per priorità; Ipertrofia 1.0, Ricomposizione/
  Definizione 0.9, Forza/Dimagrimento/Resistenza/Atletica 0.8, Fitness 0.7, Longevità 0.6, Mantenimento/Rientro/Mobilità 0.5).
  Tetto per seduta ~10 serie per muscolo.
- **Schema per ruolo dello slot** (`scheme`): es. Ricomposizione — principale 6–10 rip. (5–8 se Forza è secondaria), RIR 2,
  recupero 150 s; secondario 8–12, 120 s; complementare 10–15, RIR 1, 75 s. Forza — principale 3–6, 180 s.
- **Periodizzazione** (`weekPlans`): mesocicli di 4 (o 6) settimane; settimana 1 accumulo (RIR +1), penultima/ultima
  intensificazione (RIR −1), ultima del mesociclo **scarico**: serie ×0.5, carichi ×0.9, RIR +2.
- **Selezione esercizi** (`generate`): per ogni slot (schema di movimento) si calcola un punteggio su disponibilità attrezzatura,
  esperienza/difficoltà, preferiti, esclusioni, storico, priorità muscolari, preferenza macchine, sicurezza (limitazioni).
  Continuità: se lo slot (`slotKey`) aveva già un esercizio ancora valido viene mantenuto. Ogni esercizio ha 3 alternative e
  una motivazione testuale. Generazione deterministica (nessun random).
- **Adattamento al tempo** (`adaptToMinutes`): 20/30/45/60/90 min; rimuove prima complementari e mobilità, poi riduce serie,
  usa superserie (≤30 min) e recuperi più brevi (≤45 min), mantenendo gli esercizi principali.

## 2. Progressione dei carichi (`progression/ProgressionEngine.kt`, `LoadMath.kt`)
Ordine delle regole (la prima applicabile vince):
1. Nessuno storico → **CALIBRAZIONE** (bilanciere/multipower: bilanciere vuoto; altrimenti nessun carico imposto, l'utente
   sceglie un carico con RIR 3). Nessun carico viene mai dedotto da sesso, età o peso corporeo.
2. Dolore segnalato sull'esercizio → **HOLD_PAIN** −10% e nessun aumento.
3. Restrizione di sicurezza sulla zona → **MANTIENI**.
4. Pausa > 14 giorni → **RIENTRO** ×0.9 (15–28 gg), ×0.8 (29–56), ×0.7 (> 56).
5. Settimana di scarico → ×0.9.
6. **Doppia progressione**: tutte le serie al massimo del range con RIR ≥ target−1 → aumenta il carico del minimo incremento
   disponibile (bilanciere 2,5 kg totali, manubri secondo la lista reale, macchine 5 kg, cavi 2,5 kg…, configurabili per
   palestra); altrimenti si aumentano le ripetizioni. Salto > 12,5% segnalato. Manubrio massimo → +2 ripetizioni.
7. Due sedute consecutive sotto il minimo del range, o migliore serie < min−2 → **DIMINUISCI** ~10% (arrotondato
   all'incremento più vicino e comunque sotto il precedente).
8. **Plateau**: nessun miglioramento del 1RM stimato in 3 sedute → suggerimento di variazione/scarico.
9. Fatica elevata (check-in) → niente aumenti, RIR +1.
Corpo libero/assistito/a tempo/cardio hanno regole dedicate (ripetizioni, riduzione assistenza, durata).
- **1RM stimato**: Epley con RIR (`peso × (1 + (rip+RIR)/30)`), solo se rip+RIR ≤ 12; Brzycki disponibile nel calcolatore.

## 3. Sostituzione intelligente (`swap/SwapEngine.kt`)
Candidati con stesso schema di movimento / muscoli primari; esclusi: attrezzatura assente, stessa stazione se "occupato",
esercizi esclusi o già in seduta, esercizi che sollecitano la zona dolorante (motivo "dolore": solo stress articolare 0).
Punteggio: somiglianza muscolare, storico, difficoltà (più bassa per "troppo difficile"), tempo di setup (per "poco tempo"),
carico sistemico (per "stanco"). Restituisce 5 candidati con motivazione.

## 4. Recupero (`recovery/RecoveryEngine.kt`)
Fatica per muscolo con decadimento esponenziale (τ = 30 h) dalle serie allenanti; check-in facoltativo (energia, sonno, stress,
motivazione, indolenzimento) → punteggio 0–100: ≥70 BUONO, ≥50 PARZIALE, altrimenti FATICA ELEVATA (volume ×0.7, RIR +1,
nessun aumento). Rapporto carico acuto/cronico per segnalare picchi. Dati insufficienti → nessuna modifica.

## 5. Calendario (`schedule/Scheduler.kt`)
Sedute sui giorni preferiti; le sedute saltate vengono **ricollocate** sul prossimo giorno libero senza accumulare due sedute
nello stesso giorno e senza superare la frequenza settimanale (la coda scorre, non si sommano volumi). Esportazione ICS RFC 5545
(TZID Europe/Rome, folding a 75 ottetti). Aderenza = completate / (completate + saltate) fino a oggi.

## 6. Analisi (`analytics/AnalyticsEngine.kt`)
- Serie allenante: non riscaldamento, completata, RIR ≤ 4 o non indicato. Volume = Σ peso × rip delle serie non di riscaldamento.
- Serie per muscolo: primario 1, secondario 0,5.
- Record: carico massimo, 1RM stimato, ripetizioni massime, volume di serie; la prima seduta di un esercizio è baseline (nessun
  record); carichi di macchine/cavi confrontati solo nella stessa palestra.
- Media mobile 7 giorni, pendenza settimanale (regressione lineare), muscoli trascurati (< 4 serie/sett. nelle ultime 2).

## 7. Nutrizione (`nutrition/NutritionEngine.kt`)
- BMR Mifflin-St Jeor; TDEE = BMR × fattore attività (1,2–1,9).
- Obiettivi: deficit massimo 0,75% del peso/sett.; ricomposizione −10%; ipertrofia +7%; minimo max(BMR, 1500 M / 1200 F).
- Proteine 2,0 / 1,8 / 1,6 g/kg secondo l'obiettivo (peso di riferimento a BMI 27 se BMI > 30); grassi ≥ 0,8 g/kg o 25% kcal;
  carboidrati per differenza; acqua 35 ml/kg.
- TDEE adattivo: ≥ 14 giorni di span e ≥ 10 giorni di diario; bilancio energetico da variazione di peso (7700 kcal/kg) limitato
  a ±25% della formula, miscelato con la formula secondo la confidenza.
- BMI con avviso: non distingue massa grassa e muscolare. Nessuna stima della massa grassa da foto.

## 8. Coach (`coach/LocalCoach.kt`, `GenerativeGuard.kt`)
- Locale: riconoscimento intenti a parole chiave + estrazione di esercizio e minuti; risponde solo con dati letti tramite
  funzioni controllate (`CoachData`); se il dato manca lo dice. Il dolore ha sempre risposta prudente locale.
- Generativo opzionale: contesto minimizzato (nessun nome, età, foto, misure storiche, dati Health Connect), blocco dati
  marcato come non affidabile, output JSON validato, azioni in whitelist (durata 20/30/45/60/90, riprogramma, sostituzione con
  id esistente), sempre con conferma dell'utente.

## 9. Import CSV (`io/CsvIo.kt`)
Formati riconosciuti dall'intestazione: FitPilot, Strong, Hevy; separatore `,` o `;`; righe non valide riportate con numero;
esercizi abbinati alla libreria per nome normalizzato; sedute già importate saltate (stesso orario di inizio).
