# FitPilot AI 1.6.0 (versionCode 10600)

Si installa sopra la 1.5.0 e le precedenti: stessa chiave, nessuna migrazione del database.

**Privacy e sicurezza**
- L'APK non contiene più alcun profilo precompilato: la prima installazione parte vuota. Un controllo automatico (`tools/release/check_public_apk.py`) blocca la pubblicazione se trova dati personali nell'APK; gira in CI e nella firma.
- **Coach remoto**: provato con un finto servizio, senza rete. Fa zero richieste:
  - senza consenso;
  - dopo la revoca;
  - per le domande che riguardano il dolore.

  Con il consenso fa una sola richiesta, che non contiene nome, altezza, dati di Health Connect né peso. Se il servizio va in timeout, la risposta arriva dal coach locale.
- **Codice a barre**: senza consenso non fa nessuna ricerca online.
- **Backup**: un file incompleto o vuoto viene rifiutato e lo storico resta intatto.

**Immagini degli esercizi**
- La guida «Come si esegue» mostra solo le immagini dell'esercizio stesso. Le 55 coppie di «movimento simile» sono state riviste una per una e tolte dalla guida (`1.6.0/RIMANDI_IMMAGINI.md`).
- Quando le immagini non bastano, il dettaglio dell'esercizio offre «Vedi una variante correlata», con l'avviso esplicito che le immagini mostrano un altro esercizio.

**Oggi**
- L'azione principale è in una barra in basso, a portata di pollice: «Inizia allenamento», «Mobilità» nel giorno di riposo, «Vedi il risultato» dopo l'allenamento.
- Se una seduta è aperta, la barra mostra «Riprendi · [esercizio]».

**Durante la serie**
- Il pulsante si chiama «Salva serie».
- «Ultima volta» compare sopra la «Proposta» di oggi.
- Toccando il numero si scrive il valore esatto con la virgola (42,5). Il tasto Fatto chiude la tastiera, e campo e pulsante restano sopra la tastiera.
- Un doppio tocco veloce salva **una sola** serie. Nelle versioni precedenti poteva salvarne due: il difetto è stato trovato dal test del percorso.
- Il messaggio «Serie registrata · Annulla» ora compare in alto. Prima copriva per 10 secondi «Come si esegue», «Sostituisci» e «Dettagli».

**Recupero**
- Ci sono «−15 s», «+15 s» e «Salta», anche nella notifica.
- «Annulla» toglie la serie e ferma il recupero.

**Sostituisci**
- «Cambia esercizio» ora si chiama «Sostituisci».
- Se non esiste un'alternativa compatibile con attrezzatura e limitazioni, propone «Salta questo esercizio».
- Le esclusioni valgono anche per la seduta di mobilità.

**Riepilogo**
- Dice «Allenamento salvato», oppure «Prima seduta registrata» la prima volta.
- Per ogni esercizio fa un confronto leggibile con l'ultima volta, per esempio «Stesso carico, 2 ripetizioni in più» o «+2,5 kg, stesse ripetizioni», e solo quando le due serie sono confrontabili.
- Tolte le percentuali di volume.
- Nuovo collegamento «Apri lo storico».

**Documenti nuovi in `dist/1.6.0/`**
- Protocollo per 5 utenti.
- Prova di 5 minuti sul Samsung S25 Ultra.
- Criteri per beta e lancio.
- Matrice difetto → intervento → prova → esito → residuo.

# FitPilot AI 1.5.0 (versionCode 10500)

Correzioni nate da un **feedback utenti simulato** (5 profili inventati, non persone reali: vedi `1.5.0/FEEDBACK_SIMULATO.md`).
Si installa sopra la 1.4.0 e le precedenti (stessa chiave, nessuna migrazione del database).

- **Giorno di riposo coerente**: Oggi dice «Oggi riposo · prossimo allenamento». Il pulsante principale è «Mobilità», una seduta di circa 10–15 minuti adatta alla tua attrezzatura e alle zone da proteggere. «Inizia allenamento» resta disponibile accanto.
- **Schermata allenamento più pulita**:
  - «Termina» è in alto a destra.
  - «Avverto dolore», «Ho meno tempo» e «Metti in pausa» sono nel menu ⋮, con «Avverto dolore» in rosso e per primo. «Avverto dolore» si trova anche in «Dettagli».
  - I tre riquadri in basso sono stati tolti, così resta più spazio per l'esercizio.
- **Tempo che manca**: sotto il cronometro compare «~N′ alla fine».
- In alto si legge «1 di 4» invece di «Esercizio 1 di 4», che veniva tagliato. Con i caratteri grandi «Aggiungi sforzo» non va più a capo a metà parola.
- **La tua settimana** in Progressi: allenamenti, serie, minuti e volume confrontati con la settimana scorsa, con una frase di sintesi.
- **Traguardi**: 10 traguardi in Progressi:
  - il primo allenamento e 10, 25, 50 e 100 allenamenti;
  - 4 e 12 settimane di fila;
  - il primo record e 10 record;
  - 10.000 kg sollevati.
  Ogni traguardo mostra quanto manca.
- **Condividi** nel riepilogo di fine allenamento: crea un testo con durata, serie, kg e record, senza nome, peso corporeo o dati di salute.
- **Backup automatico** (Profilo › Dati):
  - una volta a settimana salva un backup cifrato con una password tua, in una cartella che scegli tu (anche una cartella sincronizzata nel cloud);
  - tiene gli ultimi 4 backup automatici e non tocca gli altri file;
  - le foto sono escluse;
  - «Elimina tutti i dati» lo disattiva.

# FitPilot AI 1.4.0 (versionCode 10400)

Migliorie scelte rivedendo l'app da utente esigente. Si installa sopra la 1.3.x e le precedenti (stessa chiave, nessuna migrazione).

- **Record in tempo reale**: se una serie con bilanciere, manubri o kettlebell supera il tuo miglior massimale stimato, compare «Nuovo record» con una vibrazione. Non scatta la prima volta che fai un esercizio. Le macchine sono escluse perché cambiano da palestra a palestra.
- **Dischi per lato** sugli esercizi con bilanciere, aggiornati mentre cambi il peso, per esempio «Per lato: 20 + 2,5 (bilanciere 20 kg)». Si basano sui dischi e sul bilanciere impostati per la palestra.
- **I tuoi progressi** in «Dettagli»: grafico del massimale stimato nelle ultime sedute dell'esercizio, con la variazione.
- **Settimane di fila** in Oggi (da 2 in su): quante settimane consecutive hanno almeno un allenamento.
- **Nuovo piano › Dove ti alleni**: scegli Palestra, Casa o Corpo libero e il piano usa solo l'attrezzatura disponibile lì. L'app attiva una palestra adatta già configurata oppure ne crea una nuova; quelle esistenti non vengono modificate.
- «Aggiungi sforzo» non viene più troncato con i caratteri grandi.

# FitPilot AI 1.3.1 (versionCode 10301)

- **Un'immagine per ogni esercizio**: aggiunte le illustrazioni A/B dei 43 esercizi che mostravano solo il pittogramma (fornite dal proprietario dell'app, generate con IA).
  - Ora 267 esercizi su 322 hanno immagini proprie e gli altri 55 mostrano un movimento equivalente («≈ movimento simile»).
  - Sotto ogni immagine c'è il credito corretto: «Exercise data by RepDB» oppure «Illustrazione generata con IA per FitPilot». Lo stesso è indicato in Profilo › Informazioni.
  - Le illustrazioni sono incluse solo nell'APK firmato, non nel repository pubblico.
- Si installa sopra la 1.3.0 e le precedenti (stessa chiave, nessuna migrazione).

# FitPilot AI 1.3.0 (versionCode 10300)

Rifacimento dopo il secondo riscontro: difficile passare da un esercizio all'altro, piano difficile da creare, molte immagini mancanti, troppo scorrimento.
Si installa sopra la 1.2.x e la 1.1.0 (stessa chiave, nessuna migrazione del database: i dati restano).

- **Allenamento su una sola schermata**: una pagina per esercizio, senza scorrere.
  - Si passa all'esercizio successivo o precedente con uno **swipe** o con le **frecce** accanto al nome.
  - L'icona elenco in alto apre **«Esercizi della seduta»** con immagini e serie fatte: tocchi un esercizio e ci vai subito.
  - Le serie sono bottoni («adesso» per quella in corso): tocchi una serie fatta per **correggerla o cancellarla**, con possibilità di annullare.
  - Il recupero compare al posto dell'immagine e dice qual è la prossima serie.
  - Riscaldamento, ultima volta, perché questo esercizio e come è stato scelto il carico sono raccolti in **«Dettagli»**.
  - Finite tutte le serie compare **«Termina allenamento»**.
- **Piano automatico per obiettivo** («Nuovo piano», da Piano o da Oggi):
  1. Scegli l'obiettivo da schede con immagine: Forza, Massa muscolare, Dimagrimento, Resistenza, Tonificazione, Forma fisica, Mobilità, Ripartenza, più Ricomposizione, Preparazione atletica, Benessere e Mantenimento.
  2. Indica allenamenti a settimana, minuti, livello, durata del piano e cardio. Il cardio si attiva da solo per dimagrimento, resistenza e ricomposizione.
  3. Il piano viene creato subito e mostrato giorno per giorno con le immagini degli esercizi.
- **Oggi in una schermata**: la seduta con le immagini, «Inizia allenamento», «Vedi esercizi» (in un pannello), tempo disponibile su una riga, recupero e settimana compatti.
- **Piano in una schermata**: obiettivo, settimana e fase, i giorni della settimana, «Nuovo piano» e «Dettagli», e una griglia di scorciatoie.
- **Immagini**: 279 esercizi su 322 ora mostrano un'immagine.
  - 224 hanno immagini proprie.
  - 55 usano l'immagine di un movimento equivalente controllato a mano, segnata con «≈ movimento simile».
  - Il generatore preferisce gli esercizi con immagine.
  - Gli altri 43 sono elencati in `1.3.0/IMMAGINI_DA_FORNIRE.md`.

# FitPilot AI 1.2.1 (versionCode 10201)

Interfaccia più visiva e più semplice, dopo il primo riscontro (icone e immagini poco visibili, app difficile da usare).
Si installa sopra la 1.2.0 e la 1.1.0 (stessa chiave, nessuna migrazione).

- **Allenamento**: in alto le posizioni A e B dell'esercizio, grandi (o lo schema del movimento se manca la foto). Sotto ci sono «Serie k di n» in evidenza e tre azioni con icona: Come si esegue, Cambia esercizio, Dettagli. In basso tre riquadri con icona: Avverto dolore, Ho meno tempo, Termina. «Termina» resta visibile anche con i caratteri al 200 %.
- **Oggi**: le immagini degli esercizi della seduta nella scheda principale. Immagini più grandi nell'elenco. Pulsanti del tempo che vanno a capo invece di uscire dallo schermo.
- **Libreria e «Cambia esercizio»**: un'immagine per ogni esercizio.
- **Mai un riquadro vuoto**: se un esercizio non ha la foto, compare il pittogramma del movimento.
- **Navigazione**:
  - Piano e Progressi hanno in alto una griglia di riquadri con icona (Calendario, Storico, Libreria, Programma, Record, Mappa muscolare, Corpo e misure…).
  - In Profilo il menu è subito sotto la scheda del profilo.

# FitPilot AI 1.2.0 (versionCode 10200)

Si installa sopra la 1.1.0 (stessa chiave di firma, nessuna migrazione del database: i dati restano).

## Più semplice
- **3 schede**: Oggi, Piano, Progressi. Profilo e impostazioni dall'avatar in alto.
- **Onboarding in 4 schermate**.
- **Oggi** mostra la seduta, il tempo disponibile (Completa/20/30/45/60, ricordato), i primi esercizi con immagine e «Perché questi esercizi?».

## Allenamento
- Schermata focalizzata: «Esercizio X di N», «Serie k di n», «Ultima volta», «Suggerito oggi», «Come si esegue».
- **Immagini degli esercizi** (Posizione A e B, RepDB, disponibili offline) per 224 esercizi; testo per gli altri.
- Registrazione adatta all'esercizio: carico per manubrio/kettlebell o totale con bilanciere, assistenza (esclusa dal volume), elastico, tempo, trasporti con carico e distanza facoltativi, cardio con distanza, corda con salti.
- Sforzo (RIR) facoltativo e spiegato: «Quante ripetizioni avresti potuto fare ancora?».
- **Ho meno tempo** (10–30 minuti) riduce il resto della seduta mantenendo l'esercizio in corso; **Avverto dolore** è separato.
- Fine seduta: «Termina e salva» oppure «Interrompi e riprendi più tardi».

## Affidabilità
- Serie registrate, annullate ed eliminate senza duplicati o numerazioni sbagliate; ripristino nella posizione originale.
- Errori di salvataggio mostrati con un messaggio invece di chiudere l'app.
- La seduta e il recupero sopravvivono alla chiusura forzata dell'app; funziona offline e senza permesso notifiche.
- Una seduta attiva appartiene al proprio profilo.

## Design
- Icone Lucide (ISC) come unica famiglia; Ember & Graphite rifinito; immagine di benvenuto.

# FitPilot AI 1.1.0 (versionCode 10100)

Aggiornamento di design e usabilità. Si installa sopra la 1.0.0 (stessa chiave di firma, stesso database: nessuna migrazione,
i dati restano).

## Allenamento più veloce
- **Inizia allenamento** con 1 tocco dalla schermata Oggi; **Serie completata** con 1 tocco, con carico e ripetizioni
  già proposti (ultima prestazione e progressione).
- **Recupero automatico** dopo ogni serie, con −15 s / +30 s / Salta e la serie successiva già indicata.
- **Prestazione precedente** sempre visibile nella colonna "Precedente" della tabella serie (0 tocchi).
- **Annulla** dopo ogni serie registrata o eliminata (snackbar), invece di dialoghi di conferma.
- **Cambia esercizio** con 1 tocco; RIR ("ripetizioni in riserva") selezionabile sopra il pulsante principale.
- Fine allenamento salvata anche se si esce subito dalla schermata; avviso se mancano serie previste.
- Riepilogo: variazione di volume rispetto all'ultima volta, migliore serie per esercizio, **muscoli allenati** sulla figura.

## Design "Ember & Graphite"
- Nuova identità: un solo colore d'azione (Ember), teal per il recupero, oro solo per i record; tema chiaro e scuro curati.
- Set di icone unico e coerente (disegnato in codice), nuova icona dell'app, splash e widget senza gradienti.
- Meno card: elenchi raggruppati, numeri in evidenza, testi brevi in italiano semplice.
- Tutti i comandi toccabili ≥ 48 dp (64 dp in palestra); contrasto minimo misurato 5,33:1.

## Correzioni
- Onboarding: toccare il testo di un'opzione ora la seleziona (prima reagiva solo il cerchio, e la scelta poteva non salvarsi).
- Il pulsante Serie completata attende il caricamento dei dati della seduta (evitava serie a 1 kg con tocchi rapidissimi).
- Un doppio tocco su Inizia non può aprire due sedute.
- Per gli esercizi con manubri il carico è indicato "per manubrio"; nessun carico mostrato per esercizi a corpo libero.

# FitPilot AI 1.0.0 (versionCode 10000)

Prima versione.

- Onboarding in 6 passaggi con profilo precompilato e modificabile; più profili.
- Programma generato da regole deterministiche e spiegate (12 obiettivi, 4–12 settimane, scarichi pianificati).
- Modalità palestra: carichi consigliati, riscaldamento, RIR, timer di recupero in notifica persistente con azioni, sostituzione intelligente, superserie, ripresa dopo chiusura dell'app.
- Progressione automatica dei carichi, record personali, riepilogo di fine seduta.
- Check-in di recupero, regole di sicurezza su dolore e sintomi.
- Libreria di 322 esercizi con pittogrammi vettoriali e mappa muscolare.
- Calendario con esportazione ICS, misure corporee, foto private, report.
- Nutrizione: diario, obiettivi e TDEE adattivo, 167 alimenti, codici a barre via Open Food Facts (con consenso), ricette e lista della spesa.
- Coach locale offline; coach generativo opzionale con la tua chiave API (Anthropic, OpenAI o Gemini) e consenso.
- Health Connect, backup ZIP cifrabile, CSV, widget, promemoria.
