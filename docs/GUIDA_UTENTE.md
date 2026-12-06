# FitPilot AI — Guida utente

## 1. Primo avvio (meno di 3 minuti)
1. **Benvenuto** → *Inizia*. Se è presente un profilo preimpostato, i campi sono già compilati: controllali e modificali.
2. **Dati di base**: nome, età, altezza, peso, sesso.
3. **Obiettivi**: scegli fino a 4 obiettivi in ordine di priorità (es. ricomposizione, forza).
4. **Disponibilità**: giorni a settimana, giorni preferiti, minuti per seduta, durata del programma (4–12 settimane).
5. **Esperienza e palestra**: conferma il livello e il tipo di palestra (commerciale, casa, viaggio).
6. **Limitazioni**: indica eventuali fastidi (es. spalla destra) e la loro intensità. Il programma eviterà gli esercizi che sollecitano troppo quella zona.

## 2. Le 5 sezioni
- **Oggi**: allenamento del giorno, pulsante *INIZIA ALLENAMENTO*, scelta rapida della durata (20–90 min), stato di recupero, settimana, riepilogo alimentazione, suggerimento del coach. Il *check-in* (sonno, energia, dolori) adatta la seduta.
- **Allenamenti**: programma, calendario (esportabile in ICS), storico, editor delle routine, libreria di oltre 300 esercizi con filtri, mappa muscolare.
- **Progressi**: grafici, misure corporee, foto private, record personali, report settimanale, nutrizione (diario, codici a barre, ricette, lista della spesa).
- **Coach**: domande in linguaggio naturale ("cosa faccio oggi?", "ho male alla spalla"). Funziona offline; il coach AI esterno è opzionale e richiede la tua chiave API e il consenso.
- **Profilo**: dati e obiettivi, palestre e attrezzatura, impostazioni (tema, notifiche, promemoria, vacanza, modalità casa), dati e backup, calcolatori, Health Connect, privacy.

## 3. In palestra
- Ogni esercizio mostra serie di riscaldamento, carico consigliato e ripetizioni obiettivo.
- Regola il peso con *−/+* (passi realistici in base all'attrezzatura) o scrivilo; indica le ripetizioni e il RIR (ripetizioni lasciate in riserva).
- Premi **SERIE COMPLETATA**: parte il recupero, visibile anche nella notifica con *−15 s*, *+30 s*, *Salta*.
- Menu dell'esercizio: *Sostituisci* (alternative compatibili con attrezzatura e limitazioni), aggiungi serie, sposta, rimuovi, segnala dolore, note.
- *Completata con dolore*: registra la serie e aggiorna il check-in; con dolore elevato l'app suggerisce di interrompere quel movimento.
- *Termina*: indica la fatica (RPE 1–10) e vedi il riepilogo con volume, record e indicazioni per la prossima seduta.
- Se il telefono chiude l'app, la seduta viene ripresa automaticamente.

## 4. Progressione
Se completi tutte le ripetizioni con RIR adeguato, la volta successiva il carico sale del passo minimo disponibile; se fallisci più volte, il carico viene mantenuto o ridotto; settimane di scarico sono pianificate dal programma. I dettagli sono in `docs/ALGORITHMS.md`.

## 5. Backup e trasferimento
Profilo › Dati: *Crea backup* (con o senza foto, con password facoltativa), *Ripristina*, esportazione CSV (allenamenti, misure, alimentazione), importazione CSV allenamenti, esportazione calendario. Conserva i backup fuori dal telefono.

## 6. Sicurezza
L'app non sostituisce un medico. Dolore al petto, svenimento, fiato corto anomalo o dolore acuto: interrompi e chiedi assistenza. Le regole sono descritte in `docs/SAFETY_RULES.md`.
