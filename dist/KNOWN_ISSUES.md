# Limiti noti — FitPilot AI 1.6.0

## Cosa non è stato verificato (NV)
- **Samsung Galaxy S25 Ultra reale**: tutte le prove sono su **emulatore** Android 14 (Pixel 6, 1080×2400). Restano da provare sul telefono:
  - la Samsung Keyboard con la virgola;
  - la vibrazione;
  - lo schermo bloccato con One UI;
  - la navigazione a tre tasti;
  - la fluidità a 120 Hz.

  La prova di 5 minuti è in `1.6.0/VERIFICA_S25_ULTRA.md`.
- **Utenti reali**: nessuna persona ha ancora provato la 1.6.0. Il protocollo per 5 persone è in `1.6.0/PROTOCOLLO_TEST_UTENTI.md`; il feedback della 1.5.0 era **simulato**.
- **Revisione professionale delle immagini**: le 55 coppie «movimento simile» le ho riviste io (testo e nomi), non un preparatore. Per questo sono tutte fuori dalla guida all'esecuzione.
- **Prestazioni**: nessuna misura con Macrobenchmark o profiler. È misurato solo l'avvio a freddo su emulatore, nel test smoke.
- **TalkBack**: non provato con il lettore di schermo reale.
- **Fotocamera, notifiche di sistema, Health Connect, backup automatico**:
  - non sono stati riprogettati in questa versione;
  - la regola sul consenso e l'assenza di rete sono provate da test automatici (finto servizio);
  - i flussi di sistema (scelta della cartella, permessi Health Connect, fotocamera per il codice a barre) non sono stati aperti nei test.
- **Prezzo e metriche beta**: sono ipotesi da verificare (`1.6.0/BETA_CRITERI.md`).

## Osservazioni aperte
- **Sostituisci** con «Macchinario occupato» sullo squat con bilanciere propone per primi i pistol squat: corretti come movimento, ma troppo difficili per chi è alle prime armi. Scegli l'alternativa più adatta o usa la libreria.
- Durante la seduta la riga «Proposta» non si aggiorna dopo la prima serie: resta il valore iniziale, mentre il campo tiene il carico appena usato.

## Da sapere
- Gli APK **1.4.0 e 1.5.0** consegnati in precedenza contenevano il profilo personale precompilato: non condividerli. La 1.6.0 non lo contiene.
- Nel test sull'emulatore la richiesta di sistema per le notifiche, che compare al primo allenamento, è stata accettata in anticipo. Sul telefono comparirà una volta: puoi rispondere come preferisci.
- «Vedi una variante correlata» mostra immagini di **un altro esercizio**, con un avviso: non usarle come guida.

# Limiti noti — FitPilot AI 1.5.0

## Novità 1.5.0
- **Il feedback da cui nascono le modifiche è simulato** (5 profili inventati), non raccolto da persone reali. Prima di considerare l'app definitiva serve una prova con utenti veri.
- Verifiche fatte su emulatore Android 14 (Pixel 6), **non su un Samsung reale**:
  - nel giorno di riposo Oggi mostra «Mobilità» (MOBILITY PASS);
  - in Progressi compaiono «La tua settimana» e i Traguardi (PROGRESS PASS);
  - nell'allenamento «Termina» è in alto e «Avverto dolore» e «Ho meno tempo» sono nel menu ⋮ (MENU PASS);
  - percorso guidato, pager, usabilità, robustezza, aggiornamento e caratteri 100/150/200 % sono stati ripetuti e superati.
- **Backup automatico**:
  - la scelta della cartella (selettore di sistema) e la scrittura settimanale **non sono state provate**, né su emulatore né con una cartella cloud reale. Sono coperte da test automatici solo la regola che tiene gli ultimi 4 file e la disattivazione in «Elimina tutti i dati»;
  - controlla la prima volta con «Esegui ora» che il file compaia nella cartella;
  - se dimentichi la password del backup automatico, quei file non si possono aprire.
- **Condividi**: il testo è verificato da un test automatico (nessun nome né dato di salute). L'elenco delle app di condivisione non è stato aperto nei test.
- **Seduta di mobilità**: 4 esercizi × 2 serie, circa 10–15 minuti, scelti tra quelli compatibili con attrezzatura e zone da proteggere. Non è un programma di riabilitazione.
- Sotto il cronometro, il tempo che manca («~N′ alla fine») è una stima, la stessa usata per la durata della seduta.
- I numeri dei traguardi e della settimana contano solo gli allenamenti completati in FitPilot.
- **TalkBack** non è stato provato con il lettore di schermo reale.


## Novità 1.4.0
- Su emulatore Android 14: «Dove ti alleni» presente (PLACE PASS), dischi per lato mostrati sullo squat con bilanciere (PLATES PASS), percorso guidato, pager, usabilità, robustezza e caratteri 100/150/200 % superati; i nuovi calcoli hanno test automatici dedicati.
- Il messaggio «Nuovo record», il grafico «I tuoi progressi» e le settimane di fila **non sono comparsi nelle schermate dei test**, perché i dati di prova non hanno abbastanza storico. La loro logica è coperta dai test automatici.
- Il record e il grafico usano il massimale stimato (formula di Epley, serie fino a 12 ripetizioni): è una stima, non un massimale misurato.
- Scegliendo Casa o Corpo libero nel nuovo piano, quella palestra diventa la palestra attiva. Per tornare alla palestra: Profilo › Palestre e attrezzatura, oppure di nuovo Nuovo piano › Palestra.


## Novità 1.3.1
- Le 86 illustrazioni generate con IA sono aggiunte solo all'APK firmato, perché non possono stare nel repository pubblico. Per questo i test su emulatore della CI girano senza queste illustrazioni (gli esercizi interessati mostrano il pittogramma).
  - Ho controllato localmente che tutte le 86 immagini siano nell'APK firmato, si aprano correttamente e siano elencate nel manifest.
  - Non ho visto le illustrazioni su un dispositivo o un emulatore.
- Sono illustrazioni generate con IA, non validate da un professionista dell'esercizio. A e B possono differire in proporzioni e dettagli delle macchine. Il fornitore consiglia una verifica tecnica soprattutto per JM press, landmine, macchine ed esercizi esplosivi.


## Novità 1.3.0
- Verificata solo su emulatore Android 14 (Pixel 6): **Samsung reale non verificato**. Su emulatore:
  - il percorso guidato del piano crea il piano Forza (WIZARD PASS);
  - la freccia passa all'esercizio successivo e l'elenco esercizi si apre (PAGER PASS);
  - i test di usabilità, robustezza, aggiornamento e caratteri 100/150/200 % sono passati.
- Lo swipe tra esercizi con il dito non è coperto dai test automatici: i test usano la freccia e l'elenco, che fanno la stessa cosa.
- Caratteri al 200 %: nella schermata allenamento «Aggiungi sforzo» e la didascalia dell'immagine vengono troncati; «Serie completata» e «Termina» restano visibili.
- (Risolto nella 1.3.1) 43 esercizi mostravano solo il pittogramma del movimento.
- Creando un nuovo piano, il programma attivo viene sostituito; gli allenamenti già registrati restano nello storico.


## Novità 1.2.0 da verificare
- **Samsung reale non verificato**: tutte le prove (aggiornamento da 1.1.0, offline, notifiche negate, morte del processo, caratteri 100/150/200 %) sono state fatte su emulatore Android 14.
- **TalkBack** non provato con il lettore di schermo reale.
- Caratteri al 200 %: nella schermata allenamento il pannello di inserimento copre nome e «Serie k di n» (si scorre per vederli); immagini, «Serie completata» e le tre azioni restano visibili.
- Immagini esercizi (RepDB) per 224 esercizi su 322 (aggiornato nella 1.3.0, vedi sopra).
- Lint: 29 avvisi `ProduceStateDoesNotAssignValue` sono falsi positivi (il valore viene assegnato).
- Le due alternative di design sono descritte a parole (`1.2.0/ALTERNATIVE_DESIGN.md`), non implementate.

## Non verificato su dispositivo fisico
- Test automatici eseguiti su emulatore Android 14 (API 34, Pixel 6) in GitHub Actions. **Nessun test su un dispositivo Samsung reale** né su Android 8–13 fisici.
- **Health Connect**: codice compilato e permessi dichiarati, ma lettura/scrittura reali non sono coperte dai test automatici (richiedono la concessione manuale dei permessi).
- **Scanner codici a barre**: CameraX + ZXing non verificati con una fotocamera reale (emulatore senza fotocamera). In alternativa è sempre disponibile l'inserimento manuale del codice.
- **Coach generativo**: il client HTTP non è stato provato contro le API reali (nessuna chiave usata nei test); il coach locale funziona offline.
- **Widget e promemoria**: compilati, non verificati visivamente sulla home di un dispositivo.

## Dati
- Database alimenti: 167 voci con valori indicativi; i dati CREA sono citati ma la licenza di riuso non è dichiarata dalla fonte (vedi `docs/DATA_SOURCES_LICENSES.md`). Per prodotti confezionati usa il codice a barre (Open Food Facts, ODbL).
- I prezzi della lista della spesa sono fasce indicative, non prezzi reali.
- Libreria esercizi: immagini statiche Posizione A/B (RepDB) dove approvate, altrimenti pittogramma e testo; nessun video.

## Firma
- APK firmato con schema **v2** (sufficiente per Android 7+; minSdk dell'app è 8.0). Non c'è firma v1 JAR.
- Conserva il keystore: senza la stessa chiave non è possibile aggiornare l'app sopra questa installazione.

## Interfaccia
- In modalità palestra l'intestazione "Precedente · data" viene troncata su schermi stretti (si legge "Precedente · 27").
  La prestazione precedente resta visibile riga per riga.
- Il calcolo dei dischi per il bilanciere non è mostrato in modalità palestra (c'è il calcolatore in Profilo).
- Il dettaglio esercizio mostra prima le istruzioni e poi lo storico; non c'è ancora uno storico per esercizio
  direttamente in modalità palestra.
- Non sono stati eseguiti test in orizzontale su telefono.
- La seconda tornata di revisioni indipendenti dopo le correzioni non è stata svolta: i punteggi in `SCORECARD.md` sono
  un'autovalutazione basata su misure e screenshot.
- Nel Coach, con la tastiera aperta, può comparire un piccolo spazio sopra la tastiera (barra di navigazione inferiore).
