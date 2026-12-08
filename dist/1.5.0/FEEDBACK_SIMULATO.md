# FitPilot AI — Riscontro simulato di 5 utenti (versione 1.4.0)

> **Attenzione: è una simulazione, non una prova con persone reali.**
> I cinque profili sono inventati e non contengono dati personali reali. Il riscontro è stato ricavato
> percorrendo l'app versione 1.4.0 (schermate dei test su emulatore e codice) con gli occhi di ciascun profilo.
> Serve a trovare i problemi più probabili, ma **non sostituisce** la prova con persone vere
> descritta in `../1.2.0/PROVA_PILOTA_5_PERSONE.md`, che resta da fare.

## I profili

| # | Profilo (inventato) | Livello | Dove si allena | Obiettivo | Frequenza |
|---|---|---|---|---|---|
| P1 | Principiante, 28 anni, prima volta in palestra | Principiante | Palestra commerciale | Forma fisica | 3 a settimana |
| P2 | Genitore, 41 anni, poco tempo | Intermedio | Casa, con manubri | Massa muscolare | 3 da 30–40 min |
| P3 | Impiegata, 35 anni, corre nel weekend | Principiante | Palestra | Dimagrimento | 2–3 a settimana |
| P4 | 52 anni, rientro dopo un dolore alla spalla | Principiante | Palestra | Ripartenza | 2 a settimana |
| P5 | Studente, 24 anni, si allena da 5 anni | Avanzato | Palestra con rack | Forza | 4–5 a settimana |

## Compiti eseguiti

1. Creare un piano per il proprio obiettivo.
2. Iniziare l'allenamento di oggi.
3. Registrare 3 serie e passare all'esercizio successivo.
4. Segnalare un dolore oppure accorciare la seduta.
5. Terminare e leggere il riepilogo.
6. Capire i propri progressi della settimana.
7. Mettere al sicuro i dati.

## Cosa è andato bene

- Tutti hanno creato il piano in meno di un minuto. Le schede con immagine per l'obiettivo sono state capite subito (P1, P3, P4).
- Registrare una serie con un tocco, con peso e ripetizioni già proposti, è stato il punto più apprezzato (P2, P5).
- Lo swipe e le frecce tra esercizi hanno funzionato senza spiegazioni (tutti).
- I dischi per lato e il record in tempo reale sono piaciuti molto a P5.
- P2 ha trovato giusta la scelta «Casa» nel piano.

## Problemi trovati

Gravità: **A** = blocca o confonde molto, **M** = rallenta o infastidisce, **B** = dettaglio.

| # | Chi | Gravità | Problema | Dove |
|---|---|---|---|---|
| 1 | P1, P3 | A | Nel giorno di riposo la scheda dice «Oggi è giorno di riposo» ma il grande pulsante è «Inizia allenamento»: «devo allenarmi o no?». | Oggi |
| 2 | P1, P2 | M | Durante l'allenamento troppi pulsanti: icone in alto, tre riquadri sotto l'immagine, tre riquadri in fondo. «Non so dove guardare.» | Allenamento |
| 3 | P2 | M | «Quanto manca alla fine?» La barra in alto c'è, ma non dice i minuti. | Allenamento |
| 4 | P4 | M | Con la proposta di spostare «Avverto dolore» in un menu: «deve restare facile da trovare, è la cosa più importante per me». | Allenamento |
| 5 | P3 | M | «Alla fine della settimana non so se sono andata bene.» Nessun riepilogo settimanale. | Progressi |
| 6 | P3, P5 | M | «Vorrei mandare l'allenamento al mio amico / al gruppo.» Nessun modo per condividerlo. | Riepilogo |
| 7 | P1, P3 | M | Nessun traguardo: «dopo un mese non succede niente». | Progressi |
| 8 | P2, P5 | A | «Se perdo il telefono perdo tutto?» Il backup va fatto a mano e nessuno se ne ricorda. | Profilo › Backup |
| 9 | P4 | B | Nei giorni di riposo vorrebbe «qualcosa di leggero per la spalla», non l'allenamento completo. | Oggi |
| 10 | P5 | B | «Pausa» in alto è troppo vicino a «Elenco»; la usa raramente. | Allenamento |

## Cosa cambia nella 1.5.0 (punto per punto)

| # | Correzione |
|---|---|
| 1, 9 | Nel giorno di riposo il pulsante principale diventa **«Mobilità»** (circa 10–15 min): una breve seduta di mobilità adatta alla tua attrezzatura e alle zone da proteggere. «Inizia allenamento» resta accanto, ma come scelta secondaria. |
| 2, 10 | Schermata allenamento più pulita: in basso restano solo i valori e **«Serie completata»**. «Termina» è un pulsante con il testo in alto a destra. Pausa, «Ho meno tempo» e le altre azioni sono nel menu ⋮. |
| 4 | **«Avverto dolore»** è la prima voce del menu ⋮, in rosso: raggiungibile in 2 tocchi. Resta anche in «Dettagli» dell'esercizio. |
| 3 | In alto, accanto al tempo trascorso: **«~N min alla fine»**, calcolato sulle serie che restano. |
| 5 | In Progressi: **«La tua settimana»**, cioè allenamenti, serie, volume e record rispetto alla settimana precedente. |
| 6 | Nel riepilogo: **«Condividi»**. Manda un breve testo (nome della seduta, durata, serie, volume, record) all'app che scegli tu. Non contiene dati personali e non viene inviato da solo. |
| 7 | In Progressi: **«Traguardi»**, con 10 obiettivi (primo allenamento, 10/25/50/100 allenamenti, 4 e 12 settimane di fila, primo record, 10 record, 10 000 kg di volume) e il punto in cui sei. |
| 8 | **Backup automatico settimanale** in una cartella scelta da te (per esempio quella sincronizzata con il tuo cloud), cifrato con una password tua. La password resta salvata in modo protetto sul telefono. Restano gli ultimi 4 backup. |
