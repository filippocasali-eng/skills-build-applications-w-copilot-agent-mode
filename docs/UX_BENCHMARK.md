# FitPilot AI — Benchmark UX

> Ricerca del 2026-12-06. Le app non sono state installate né provate: il benchmark si basa su documentazione ufficiale, recensioni indipendenti e segnali dalle recensioni utenti (vedi `MARKET_RESEARCH.md`). **Nessun conteggio di tap misurato direttamente**: dove un valore non è documentato è indicato "non disponibile".

## 1. Onboarding

| Aspetto | Osservazioni | Fonte |
|---|---|---|
| Lunghezza media nel settore | Le app Health & Fitness hanno in media ~36 schermate di onboarding (studio su 1.460 flussi di 986 app) | https://mobbin.com/blog/the-long-onboarding-a-study-of-1-460-flows |
| Completamento | Health & Fitness: 65,1% di completamento dell'onboarding (vs 89,8% Utility) — correlazione, non causalità | https://adapty.io/state-of-onboarding/report/ |
| Retention | Benchmark (datato, campione non chiaro): retention al giorno 14 ~12% per Health & Fitness | https://www.airship.com/?p=16834 |
| Questionario per piano | MacroFactor Workouts, Gravl, Gymverse, Fitbod chiedono obiettivo, esperienza, attrezzatura, agenda | MARKET_RESEARCH §3 |
| Numero esatto di schermate per singola app | non disponibile | — |

**Implicazione**: un onboarding lungo è tipico (spesso funzionale al paywall), ma il completamento è basso. FitPilot: **≤ 6 domande essenziali**, poi prima seduta subito; domande secondarie distribuite nel tempo (progressive profiling).

## 2. Logging del set

| App | Pattern di interazione documentato | Tap per set |
|---|---|---|
| Strong | Valori pre-compilati dalla seduta precedente, spunta di completamento; percepita come la più veloce | non disponibile (non misurato) |
| Hevy | Valori pre-compilati, spunta, tipi di set (riscaldamento/drop/cedimento) | non disponibile |
| Alpha Progression | Raccomandazioni per set + RIR opzionale; UI RIR criticata | non disponibile |
| Gravl | Feedback Facile/Ideale/Difficile per esercizio | non disponibile |
| JuggernautAI | RPE/RIR dopo ogni set (più input per set) | non disponibile |
| Garmin (Connect+) | Ripetizioni rilevate dal polso, correzione sul telefono | non disponibile |

Fonti: https://setgraph.app/ai-blog/hevy-vs-strong [fonte concorrente], https://www.hevyapp.com/?p=18340 [fonte concorrente], https://android-stats.com/d/com.alphaprogression.alphaprogression/reviews , https://the5krunner.com/2026/04/20/garmin-connect-plus-review/ .

**Obiettivo FitPilot (di progetto, non benchmark misurato)**: 1 tap per un set eseguito come suggerito; 2–3 tap se si modifica carico o ripetizioni; RIR opzionale con 1 tap aggiuntivo.

## 3. Timer di recupero

| Comportamento | Esempi | Note |
|---|---|---|
| Avvio automatico al completamento del set | Hevy, Strong | Standard di mercato |
| Durata per esercizio modificabile al volo | Hevy | Fonte Hevy |
| Durata per singolo set | Strong (secondo Hevy) | Da verificare |
| Attivabile/disattivabile per esercizio, anche in superset | Hevy | Fonte Hevy |
| Recupero non prescritto | RP Hypertrophy (secondo recensione concorrente) | Critica |
| Notifica su schermata di blocco non affidabile | segnalato per un'altra app (Strongsplit) | Rischio tecnico noto su mobile |

**FitPilot**: timer automatico con durata derivata dal tipo di esercizio (composto/isolamento) e dall'obiettivo; notifica foreground persistente con countdown e azioni (+15 s, Salta); vibrazione + suono opzionale; nessuna perdita del timer con schermo spento.

## 4. Navigazione

| App | Struttura osservata | Fonte |
|---|---|---|
| Samsung Health (2026) | Riorganizzata su 5 pilastri (Attività, Mindfulness, Nutrizione, Sonno, Parametri vitali) | https://www.sammobile.com/news/major-samsung-health-update-revamped-ui-new-ai-features |
| Hevy | Feed social + allenamento + profilo (social aggiunge complessità secondo terzi) | https://setgraph.app/ai-blog/hevy-vs-strong |
| Altre | Struttura a tab specifica: non disponibile | — |

**FitPilot — 5 tab**:
1. **Oggi** — check-in prontezza, seduta del giorno (avvio in 1 tap), riepilogo nutrizione, messaggio del coach.
2. **Allenamenti** — piano/mesociclo, calendario, schede, libreria esercizi, mappa muscolare.
3. **Progressi** — grafici esercizi, volume per muscolo, PR, body tracker.
4. **Coach** — messaggi del coach locale, "Perché?", coach generativo opzionale.
5. **Profilo** — dati, obiettivi, attrezzatura, Health Connect, backup, abbonamento, accessibilità.

Nutrizione: accessibile da Oggi (card) e come sezione dedicata in Progressi/Oggi, evitando un 6° tab.

## 5. Progressive disclosure

- Principianti: mostrare carico e ripetizioni; RIR, tipi di set, periodizzazione dietro "Opzioni avanzate".
- Esperti: modalità "avanzata" in Profilo che espone RIR, %1RM, editor mesociclo.
- Spiegazioni algoritmo su richiesta ("Perché?"), non imposte.
- Motivazione: Alpha Progression riceve critiche sulla complessità di RIR/periodizzazione; RP è descritto come poco adatto ai principianti.

## 6. Accessibilità

Dati sull'accessibilità delle app concorrenti: **non disponibili** nelle fonti consultate. Requisiti FitPilot (da linee guida Android/Material e WCAG 2.2):
- Target touch ≥ 48 dp; in gym mode ≥ 64 dp.
- Contrasto ≥ 4,5:1; tipi di set e stati mai indicati solo dal colore.
- Supporto TalkBack con etichette in italiano (es. "Serie 2 di 4, 80 chilogrammi, 8 ripetizioni, completata").
- Supporto ridimensionamento font fino a 200% senza troncamenti nei controlli principali.
- Riduzione animazioni rispettando l'impostazione di sistema.
- Feedback aptico per completamento set e fine recupero.

## 7. Lamentele UX ricorrenti (segnali)

| Lamentela | App | Fonte |
|---|---|---|
| Rinnovi/disdette poco trasparenti | Freeletics, Fitbod | Trustpilot (URL in MARKET_RESEARCH) |
| Impossibile saltare/riordinare sedute | Freeletics | https://www.trustpilot.com/review/freeletics.com |
| Pianificazione settimanale rigida | Gymverse | scheda App Store (estratto) |
| Esercizi "casuali"/troppi per muscolo | Fitbod | https://dr-muscle.com/fitbod-review-reddit/ [fonte concorrente] |
| Limiti free (routine, storico) | Strong (3 routine), Hevy (4 routine, 3 mesi storico) | schede App Store, help.hevyapp.com |
| Sync wearable/salute instabile | Hevy, Strong | help.hevyapp.com, recensioni App Store |
| Login/sync account | Nike Training Club | whistleout.com |
| UI RIR/periodizzazione complessa | Alpha Progression | android-stats.com |
| Crash a metà allenamento | Hevy (aggregatore) | justuseapp.com |
| Video non disponibili offline | Gymverse | scheda App Store (estratto) |

## 8. Principi UX per FitPilot

1. **Una mano, pollice in basso**: in gym mode tutti i controlli primari nel terzo inferiore; schermo sempre acceso opzionale.
2. **1 tap = set fatto**: valori pre-compilati dal motore; modifica con stepper grandi.
3. **Il timer non si perde mai**: notifica foreground con countdown, azioni rapide, vibrazione.
4. **Avvio seduta in ≤ 2 tap da "Oggi"**.
5. **Spiega, non imporre**: ogni suggerimento ha un "Perché?" in linguaggio semplice.
6. **Flessibilità**: spostare, saltare, sostituire senza penalità; il piano si riadatta.
7. **Offline sempre**: nessuna schermata bloccata da rete; stato salvato a ogni set.
8. **Onboarding minimo**: ≤ 6 domande, profilazione progressiva.
9. **Tono non giudicante** (coach e nutrizione): niente colpevolizzazione per sedute saltate o calorie superate.
10. **Trasparenza commerciale**: cosa è gratuito è chiaro; promemoria prima dei rinnovi.
11. **Italiano nativo**: terminologia da palestra italiana (scheda, serie, ripetizioni, recupero, carico), unità metriche, formati data italiani.
12. **Accessibile per impostazione predefinita** (sezione 6).
