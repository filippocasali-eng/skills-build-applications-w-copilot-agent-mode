# Scorecard FitPilot AI 1.1.0

Scala 0–10. Obiettivo richiesto: ≥ 9.

**Fonte dei punteggi.** È un'autovalutazione basata su misure automatiche (run CI n. 30) e sugli screenshot reali
dell'emulatore. Le 7 revisioni indipendenti (product designer, UI/UX designer, UX researcher, architetto Android, QA,
utente principiante, utente esperto) avevano dato **5–7** alla versione di metà lavoro; i loro rilievi sono stati
corretti, ma una seconda tornata di revisioni indipendenti **non** è stata svolta.

**Esito.** Dove il punteggio è sotto 9, la colonna "Cosa manca" dice perché. L'obiettivo ≥ 9 è raggiunto in 5
dimensioni su 14. La media è **8,5**: l'obiettivo complessivo **non** è pienamente raggiunto.

| # | Dimensione | Voto | Evidenza | Cosa manca per 9+ |
|---|---|---|---|---|
| 1 | Efficienza delle azioni | **9,5** | Misurati: avvio 1 tap, serie 1 tap, recupero 0, precedente 0, cambio esercizio 1, 14 funzioni in 1–2 tap | — |
| 2 | Uso in palestra con una mano | **9** | Azione principale 64 dp nella zona del pollice; stepper e RIR in basso; 0 conflitti di tocco | — |
| 3 | Prevenzione errori, annulla, feedback | **9** | Annulla dopo serie ed eliminazione; pulsante attivo solo a dati caricati; avvio atomico; serie modificabile con un tocco; avviso serie mancanti | — |
| 4 | Colore, contrasto, tema chiaro/scuro | **9** | Contrasto minimo misurato 5,33:1 su 40 coppie; screenshot chiaro e scuro di 20+ schermate | — |
| 5 | Affidabilità e dati | **9** | Schema invariato, stessa firma, salvataggio immediato, ripresa sessione testata in E2E | Test di aggiornamento 1.0→1.1 su dispositivo fisico |
| 6 | Coerenza del design system | 8,5 | Token unici, set di icone unico, regole in `docs/DESIGN_SYSTEM.md` | Alcune schermate secondarie (report, impostazioni) meno curate delle principali |
| 7 | Tipografia e gerarchia | 8,5 | Numeri in condensato con cifre tabulari; niente eyebrow | Etichetta "Precedente · data" troncata su schermi stretti |
| 8 | Prestazioni | 8,5 | Avvio a freddo mediana 1199 ms (5 misure); pulsante attivo in 6 ms | Misure solo su emulatore; nessun profilo Baseline/macrobenchmark |
| 9 | Identità visiva (anti-"AI slop") | 8 | Un solo colore d'azione, niente gradienti né neon, icona e splash coerenti (confronti in `screenshots/prima_dopo/`) | Nessuna verifica con utenti reali; personalità ancora sobria |
| 10 | Linguaggio e chiarezza per principianti | 8 | Testi brevi in italiano, "rip. in riserva" invece di RIR, carico "per manubrio" | Alcuni nomi di esercizi restano tecnici o inglesi (es. "Bird dog", "Bayesian curl") |
| 11 | Funzioni innovative | 8 | Avvio 1 tap, precompilazione intelligente, recupero automatico, cambio esercizio intelligente, ripresa sessione, prestazione precedente, muscoli allenati, analisi del volume | Calcolo dischi e storico per esercizio non ancora in palestra |
| 12 | Accessibilità | 8 | Target ≥ 48 dp misurati, descrizioni TalkBack, timer annunciato a tappe, righe intere selezionabili | Nessun test automatico con caratteri ingranditi né in orizzontale |
| 13 | Icone e illustrazioni | 7,5 | Set unico disegnato in codice, figura anatomica, pittogrammi vettoriali, offline e originali | Pittogrammi degli esercizi schematici; nessuna illustrazione per gli stati vuoti |
| 14 | Architettura, codice, test | 8 | 109 unit test, copertura motore 97,3%, E2E + tour + metriche di usabilità in CI | Accesso ai DAO ancora dalla UI; nessun ViewModel per schermata |

I suggerimenti di carico e i check-in sono indicazioni di allenamento, non prescrizioni mediche: l'app lo dichiara
nei testi e rimanda a un professionista in caso di dolore.
