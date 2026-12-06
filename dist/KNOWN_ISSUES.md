# Limiti noti — FitPilot AI 1.1.0

## Non verificato su dispositivo fisico
- Test automatici eseguiti su emulatore Android 14 (API 34, Pixel 6) in GitHub Actions. **Nessun test su un dispositivo Samsung reale** né su Android 8–13 fisici.
- **Health Connect**: codice compilato e permessi dichiarati, ma lettura/scrittura reali non sono coperte dai test automatici (richiedono la concessione manuale dei permessi).
- **Scanner codici a barre**: CameraX + ZXing non verificati con una fotocamera reale (emulatore senza fotocamera). In alternativa è sempre disponibile l'inserimento manuale del codice.
- **Coach generativo**: il client HTTP non è stato provato contro le API reali (nessuna chiave usata nei test); il coach locale funziona offline.
- **Widget e promemoria**: compilati, non verificati visivamente sulla home di un dispositivo.

## Dati
- Database alimenti: 167 voci con valori indicativi; i dati CREA sono citati ma la licenza di riuso non è dichiarata dalla fonte (vedi `docs/DATA_SOURCES_LICENSES.md`). Per prodotti confezionati usa il codice a barre (Open Food Facts, ODbL).
- I prezzi della lista della spesa sono fasce indicative, non prezzi reali.
- Libreria esercizi: pittogrammi vettoriali schematici, nessun video.

## Firma
- APK firmato con schema **v2** (sufficiente per Android 7+; minSdk dell'app è 8.0). Non c'è firma v1 JAR.
- Conserva il keystore: senza la stessa chiave non è possibile aggiornare l'app sopra questa installazione.

## Interfaccia
- In modalità palestra l'intestazione "Precedente · data" viene troncata su schermi stretti (si legge "Precedente · 27").
  La prestazione precedente resta visibile riga per riga.
- Il calcolo dei dischi per il bilanciere non è mostrato in modalità palestra (c'è il calcolatore in Profilo).
- Il dettaglio esercizio mostra prima le istruzioni e poi lo storico; non c'è ancora uno storico per esercizio
  direttamente in modalità palestra.
- Non sono stati eseguiti test automatici con caratteri di sistema ingranditi (font scale 1,3+) né in orizzontale su telefono.
- La seconda tornata di revisioni indipendenti dopo le correzioni non è stata svolta: i punteggi in `SCORECARD.md` sono
  un'autovalutazione basata su misure e screenshot.
- Nel Coach, con la tastiera aperta, può comparire un piccolo spazio sopra la tastiera (barra di navigazione inferiore).
