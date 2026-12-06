# FitPilot AI — Catalogo funzionalità

> Catalogo consolidato e deduplicato delle migliori funzionalità osservate (ricerca del 2026-12-06, vedi `MARKET_RESEARCH.md`).
> "Ispirato da" indica le app in cui il *concetto* è stato osservato; FitPilot lo implementa in modo originale, **senza copiare interfacce, testi, nomi commerciali, icone o marchi**.
> Priorità: **Must** = MVP; **Should** = release successiva; **Could** = backlog.

## A. Onboarding e profilo

| ID | Funzionalità | Ispirato da | Priorità | Implementazione originale FitPilot |
|---|---|---|---|---|
| F-001 | Questionario iniziale breve (obiettivo, esperienza, giorni/settimana, durata, attrezzatura, limitazioni) | MacroFactor Workouts, Fitbod, Gravl, Gymverse | Must | Max 6 schermate, una domanda per schermata, risposte a "chip" grandi; tutto modificabile poi in Profilo. Calcolo locale. |
| F-002 | Profili attrezzatura multipli (palestra, casa, viaggio) | MacroFactor Workouts (profili palestra), Fitbod | Should | "Luoghi" con elenco attrezzi; il motore sostituisce esercizi equivalenti per pattern di movimento. |
| F-003 | Stima iniziale dei carichi senza test massimali | FitnessAI, Gravl | Must | Prima seduta "di calibrazione": l'utente indica un carico comodo; il motore stima e1RM con formula di Epley/Brzycki e RIR dichiarato. |

## B. Programmazione

| ID | Funzionalità | Ispirato da | Priorità | Implementazione originale FitPilot |
|---|---|---|---|---|
| F-010 | Generazione piano a mesocicli (4–6 settimane + scarico) | RP Hypertrophy, Boostcamp, MacroFactor Workouts | Must | Template di split (Full body, Upper/Lower, PPL) scelti per giorni disponibili; volume per muscolo crescente nel mesociclo. |
| F-011 | Programmi predefiniti + editor personalizzato | Hevy, Strong, Boostcamp, Alpha Progression | Must | Editor schede con drag & drop, superset, note; nessun limite artificiale al numero di routine nel free. |
| F-012 | Selezione esercizi consapevole del recupero | Fitbod | Should | Se un muscolo ha recupero < soglia, il motore propone varianti a minor carico sistemico, senza stravolgere la scheda. |
| F-013 | Calendario flessibile: sposta/salta/recupera sedute | Gap da critiche a Freeletics e Gymverse | Must | Drag della seduta nel Calendario; il motore ricompatta la settimana e avvisa se due sedute pesanti sono consecutive. |
| F-014 | Sostituzione esercizio con equivalenti | Fitbod, Gravl | Must | Tasto "Sostituisci": alternative filtrate per pattern, muscolo e attrezzatura disponibile. |
| F-015 | Data obiettivo / evento con picco | JuggernautAI | Could | L'utente imposta una data; il motore riduce volume e alza intensità nelle 2 settimane precedenti. |

## C. Progressione e fatica

| ID | Funzionalità | Ispirato da | Priorità | Implementazione originale FitPilot |
|---|---|---|---|---|
| F-020 | Motore di sovraccarico progressivo a regole, spiegabile | MacroFactor Workouts (rule-based), Alpha Progression, Boostcamp Auto Progression | Must | Doppia progressione (range di ripetizioni → incremento carico), incrementi minimi per attrezzo; ogni suggerimento mostra il motivo in una riga ("Hai chiuso 3×12 con RIR 2: +2,5 kg"). |
| F-021 | RIR/RPE opzionale per set | Alpha Progression, JuggernautAI, StrengthLog, Hevy | Must | Selettore RIR 0–4+ opzionale accanto al set; se assente il motore usa solo ripetizioni/carico. |
| F-022 | Feedback rapido per esercizio (Facile / Giusto / Duro) | Gravl | Must | Tre pulsanti grandi a fine esercizio; mappati a delta RIR stimato. |
| F-023 | Autoregolazione intra-seduta | JuggernautAI | Should | Se il primo set supera nettamente l'RPE target, propone di ridurre il carico o eliminare un set; se troppo facile, propone +carico. |
| F-024 | Deload automatico (stallo, inattività, fatica) | StrongLifts, RP Hypertrophy | Must | Regole: 2 sedute consecutive sotto target → −10%; >10 giorni di pausa → rientro ridotto; fine mesociclo → settimana di scarico. |
| F-025 | Check-in di recupero pre-seduta | RP Hypertrophy (soreness/pump), Fitbod (recupero manuale) | Must | 4 cursori (sonno, energia, indolenzimento, stress) in < 15 s; punteggio "Prontezza" che modula volume del giorno (±1 set) con spiegazione. |
| F-026 | Feedback post-seduta (indolenzimento/pump/prestazione) | RP Hypertrophy | Should | Domanda opzionale alla seduta successiva sullo stesso muscolo; regola il volume settimanale. |
| F-027 | Stima e1RM e record personali | StrengthLog, Strong, Hevy, Gymshark | Must | Calcolo locale e1RM; badge PR (peso, ripetizioni, volume) senza animazioni invadenti. |

## D. Gym mode (esecuzione)

| ID | Funzionalità | Ispirato da | Priorità | Implementazione originale FitPilot |
|---|---|---|---|---|
| F-030 | Log del set in 1 tap con valori pre-compilati | Strong, Hevy | Must | Riga set con carico/ripetizioni suggeriti; tap sul cerchio = completato; modifica con stepper grandi (±2,5 kg, ±1 rip.). |
| F-031 | Timer di recupero automatico | Hevy, Strong | Must | Parte al completamento del set; durata per esercizio (composti più lunghi); notifica + vibrazione; visibile in schermata di blocco tramite notifica foreground; +15/−15 s. |
| F-032 | Modalità a una mano / schermo sempre acceso | Gap UX | Must | Controlli nella metà inferiore dello schermo; opzione keep-screen-on; tipografia grande. |
| F-033 | Calcolatore dischi e riscaldamento | JuggernautAI | Should | Mostra dischi per lato in base al bilanciere configurato; serie di riscaldamento generate (40/60/80%). |
| F-034 | Superset, drop set, set di riscaldamento | Hevy, Strong | Should | Tipi di set marcati con etichetta testuale (accessibile) oltre al colore. |
| F-035 | Note per esercizio persistenti | Strong, Hevy | Should | Nota mostrata alla seduta successiva (es. "sedile 4"). |
| F-036 | Ripresa sessione dopo chiusura/crash | Critiche Hevy (crash a metà allenamento) | Must | Stato seduta salvato a ogni set in DB locale; ripristino automatico. |

## E. Esercizi e anatomia

| ID | Funzionalità | Ispirato da | Priorità | Implementazione originale FitPilot |
|---|---|---|---|---|
| F-040 | Libreria esercizi offline in italiano | JEFIT, MuscleWiki, Gymshark | Must | Schede con muscoli primari/secondari, cue tecnici, errori comuni scritti in italiano dal team; illustrazioni/animazioni originali. |
| F-041 | Mappa muscolare interattiva | MuscleWiki, Muscle & Motion, Fitbod | Must | SVG corpo fronte/retro disegnato ex novo; tap su muscolo → esercizi; overlay volume settimanale e recupero. |
| F-042 | Esercizi personalizzati | Hevy, StrengthLog | Must | Creazione illimitata con muscoli, attrezzo, tipo di carico. |
| F-043 | Errori comuni e varianti per livello | Muscle & Motion | Could | Sezione "Attenzione a…" e regressioni/progressioni. |

## F. Progressi e statistiche

| ID | Funzionalità | Ispirato da | Priorità | Implementazione originale FitPilot |
|---|---|---|---|---|
| F-050 | Grafici per esercizio (e1RM, carico max, volume) | Strong, Hevy, Alpha Progression | Must | Grafici locali, storico illimitato anche nel free. |
| F-051 | Volume settimanale per muscolo (set utili) | Hevy Pro, Boostcamp Muscle Tracker, RP | Must | Barre per muscolo con fascia "target" del mesociclo. |
| F-052 | Punteggio di forza relativo | Fitbod (strength score), Boostcamp (Strength Score) | Could | Indice proprio basato su e1RM/peso corporeo, con spiegazione della formula. |
| F-053 | Body tracker (peso, misure, foto locali) | Hevy Pro, Cronometer Gold | Must | Foto salvate solo in locale/cifrate; media mobile del peso. |
| F-054 | Riepilogo settimanale | MacroFactor (check-in), Garmin | Should | Card domenicale: sedute, volume, PR, aderenza nutrizionale, suggerimento della settimana. |

## G. Nutrizione

| ID | Funzionalità | Ispirato da | Priorità | Implementazione originale FitPilot |
|---|---|---|---|---|
| F-060 | Target calorie/macro adattivi settimanali | MacroFactor | Should | Stima del dispendio da trend del peso + calorie registrate; aggiustamento settimanale, tono non giudicante. |
| F-061 | Diario alimentare con database offline italiano | YAZIO, MyFitnessPal, Cronometer | Must | Database alimenti generici (fonti open/pubbliche con licenza compatibile); pasti frequenti in 1 tap. |
| F-062 | Scanner barcode gratuito | MyFitnessPal (a pagamento), Cronometer | Should | Scansione on-device; lookup in cache locale + fonte open opzionale online. |
| F-063 | Collegamento nutrizione ↔ allenamento | Gap (MacroFactor Workouts al lancio non collega) | Should | Proteine target legate al peso e alla fase (massa/definizione); il coach segnala calo energetico + deficit elevato. |
| F-064 | Micronutrienti principali | Cronometer | Could | Fibre, ferro, calcio, vit. D, B12 dove il dato è disponibile. |

## H. Coach

| ID | Funzionalità | Ispirato da | Priorità | Implementazione originale FitPilot |
|---|---|---|---|---|
| F-070 | Coach locale a regole (offline) | MacroFactor Workouts (rule-based), StrongLifts | Must | Motore di regole che genera messaggi in italiano su prontezza, stallo, aderenza, PR; nessuna rete richiesta. |
| F-071 | Coach generativo opzionale (opt-in) | Freeletics, Google Health (Gemini), Gravl | Could | Attivabile esplicitamente; invia solo un riassunto minimo e anonimo; risposte vincolate ai dati dell'utente e con avvertenze sanitarie. |
| F-072 | Spiegazioni "Perché?" su ogni suggerimento | Gap (critiche a Fitbod/FitnessAI) | Must | Link "Perché?" accanto a carico, volume e deload. |

## I. Integrazioni, dati e fiducia

| ID | Funzionalità | Ispirato da | Priorità | Implementazione originale FitPilot |
|---|---|---|---|---|
| F-080 | Health Connect (lettura/scrittura) | Gravl, Strong (beta), Samsung Health | Must | Scrive sessioni di allenamento e peso; legge passi, sonno, FC a riposo per il check-in. |
| F-081 | Esportazione/backup dati (CSV/JSON) | Strong, Hevy | Must | Export locale e backup cifrato su file scelto dall'utente. |
| F-082 | Wear OS (timer e log dal polso) | Hevy, Garmin Live Activity | Could | Tile con timer di recupero e conferma set. |
| F-083 | Free tier generoso, abbonamento trasparente | Hevy, StrengthLog, Gymshark, Caliber; gap da critiche Freeletics/Fitbod | Must | Nessun limite su routine/storico nel free; promemoria prima del rinnovo; disdetta spiegata in-app. |
| F-084 | Privacy by design (dati in locale) | Gap | Must | Nessun account obbligatorio; telemetria opt-in. |

## Riepilogo priorità
- **Must**: F-001, F-003, F-010, F-011, F-013, F-014, F-020, F-021, F-022, F-024, F-025, F-027, F-030, F-031, F-032, F-036, F-040, F-041, F-042, F-050, F-051, F-053, F-061, F-070, F-072, F-080, F-081, F-083, F-084.
- **Should**: F-002, F-012, F-023, F-026, F-033, F-034, F-035, F-054, F-060, F-062, F-063.
- **Could**: F-015, F-043, F-052, F-064, F-071, F-082.
