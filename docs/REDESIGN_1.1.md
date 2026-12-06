# FitPilot AI 1.1 – Analisi, benchmark e piano di redesign (Fase 2)

Base analizzata: versione 1.0.0 (commit `c697f54`, tag locale `fitpilot-v1.0.0`). Le schermate "prima" sono catturate dal tour
automatico `UiTour` su emulatore (API 34, Pixel 6) eseguito sul codice 1.0.0, prima di ogni modifica grafica.

## 1. Inventario

- **5 tab**: Oggi, Allenamenti, Progressi, Coach, Profilo.
- **36 destinazioni** di navigazione:
  - check-in;
  - modalità palestra e riepilogo;
  - programma, calendario, storico, dettaglio seduta, editor routine;
  - libreria ed esercizio;
  - mappa muscolare, corpo, record, foto, report;
  - nutrizione, scanner barcode, ricette, spesa;
  - profilo, palestre, impostazioni, dati, calcolatori, Health Connect, coach AI, privacy, info.
- **Stack**: Compose + Material 3 (BOM 2024.12.01), Room (24 tabelle), DataStore, WorkManager, servizio in primo piano per il
  timer di recupero.

## 2. Percorsi utente analizzati

| Percorso | 1.0.0 (tap/attriti) | Problema |
|---|---|---|
| Avviare l'allenamento | Oggi → scorri la card → "Inizia" | Il pulsante stava sotto la lista esercizi: su schermi normali serviva scorrere. |
| Registrare carico, serie e rip. | Card esercizio → stepper → "Serie completata" in fondo alla card | Stepper e pulsante principale erano nel contenuto scorrevole, spesso fuori dalla zona del pollice. Dopo il recupero bisognava scorrere di nuovo. |
| Vedere la prestazione precedente | Non disponibile in modalità palestra | Mancanza funzionale: Strong e Hevy mostrano la colonna "Precedente" per ogni serie. |
| Gestire il recupero | Banner con −15/+30/Salta | Funzionale, ma il countdown era piccolo, senza feedback a fine recupero se lo schermo era aperto. |
| Sostituire un esercizio | ⋮ → "Sostituisci esercizio" | Azione frequente in palestra (macchina occupata) nascosta in un menu. |
| Terminare la seduta | "Termina allenamento" in barra inferiore → dialogo | OK. |
| Vedere i progressi | Tab Progressi | OK nei contenuti. Grafici piatti e numeri poco leggibili. |
| Modificare il programma | Allenamenti → Programma / Routine | OK. |

## 3. Problemi individuati

**Grafici e visivi**
- Palette blu/teal generica, molto simile ai template Material.
- Card elevate con ombre ovunque: nessuna gerarchia, tutto ha lo stesso peso ("template look").
- Icone di sistema incoerenti con il significato:
  - Stella per i Progressi, Faccia per il Coach, Calendario per gli Allenamenti;
  - emoji ⏸ ▶ 🏆 ✓ usate come icone.
- Numeri chiave (carico, durata, recupero) in testo normale, senza cifre tabulari: i valori "saltano" mentre cambiano.

**Usabilità in palestra**
- Azione principale fuori dalla zona del pollice.
- Nessuna colonna "Precedente".
- "Sostituisci" nascosto nel menu.
- Nessun indicatore di avanzamento della seduta.

**Accessibilità**
- Intestazioni di sezione senza semantica `heading`.
- Target di 40dp sui chip RIR.
- Indicatori di stato settimanali solo testuali.

**Tecnici**
- La modalità palestra veniva ricomposta per intero ogni 500 ms (ticker letto alla radice): lavoro inutile e consumo di batteria.
- Nessun layout per schermi larghi: su tablet e in orizzontale la UI veniva solo allargata.
- Test di screenshot fragili, dipendenti dallo scroll.

## 4. Benchmark (Hevy, Strong, Fitbod, JEFIT, Freeletics, Technogym)

Fonti e metodo in `UX_BENCHMARK.md` e `COMPETITOR_MATRIX.md`. Le app non sono state installate: i pattern sono quelli documentati
pubblicamente.

| Pattern | Chi lo usa | Adottato in 1.1 |
|---|---|---|
| Tabella serie con colonna "Precedente" | Strong, Hevy, JEFIT | Sì |
| Valori precompilati, 1 tap per serie | Strong, Hevy | Sì: già presente, ora nella zona del pollice |
| Timer di recupero prominente con ±tempo | Hevy, Strong, JEFIT | Sì: anello grande, ±15/30 s, vibrazione a fine recupero |
| Sostituzione esercizio in 1 tap | Fitbod | Sì: pulsante "Sostituisci" visibile |
| Card "allenamento di oggi" con stima durata e muscoli | Fitbod, Freeletics | Sì: card hero con metriche |
| Prontezza/recupero a colpo d'occhio | Fitbod (recovery), Technogym | Sì: anello di recupero |
| Riepilogo celebrativo con record | Hevy, Strong | Sì: pannello "Allenamento completato" e record in oro |
| Settimana come striscia di 7 giorni | Freeletics, Technogym | Sì |

## 5. Piano prioritizzato

| Priorità | Intervento | Stato |
|---|---|---|
| P0 | Design system centralizzato: palette, tipografia condensata con cifre tabulari, forme, spaziature, icone proprie, aptica | Fatto |
| P0 | Modalità palestra a una mano: barra fissa nella zona del pollice, tabella serie con "Precedente", Sostituisci/+Serie visibili, timer ad anello, avanzamento seduta | Fatto |
| P0 | Oggi: pulsante "Inizia" visibile senza scorrere, metriche, anello di recupero, settimana a 7 giorni | Fatto |
| P1 | Riepilogo: pannello completamento, record con icona trofeo | Fatto |
| P1 | Componenti condivisi (card tonali, stati vuoto/errore/caricamento, grafici con area, barre arrotondate, intestazioni accessibili) applicati a tutte le schermate | Fatto |
| P1 | Navigazione adattiva (rail ≥ 600dp, contenuto max 760dp) | Fatto |
| P1 | Prestazioni: ticker isolato nei soli testi che cambiano | Fatto |
| P2 | Onboarding: barra di avanzamento, schermata di benvenuto con marchio | Fatto |
| P2 | Material 3 Expressive (componenti flessibili, motion scheme) | Rinviato: richiede BOM 2026.x, quindi un cambio di stack non necessario |
| P2 | Widget e notifiche ridisegnati | Rinviato |

Vincoli rispettati:
- nessuna funzionalità rimossa;
- nessuna modifica allo schema Room, quindi nessuna migrazione e nessun rischio per i dati;
- stesso `applicationId` e stessa chiave di firma: l'aggiornamento si installa sopra la 1.0.0 mantenendo i dati;
- `versionCode` 10100, `versionName` 1.1.0.
