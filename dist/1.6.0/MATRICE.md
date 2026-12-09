# FitPilot AI 1.6.0: matrice difetto → intervento → prova → esito → residuo

Le prove sono test automatici: unit test (Robolectric) e test strumentali su **emulatore Android 14 (Pixel 6)** nella CI GitHub, con un profilo **sintetico** («Utente Test»). **NV** = non verificato: manca la prova, quindi il punto non conta come superato.

| # | Difetto | Intervento | Prova | Esito | Residuo |
|---|---|---|---|---|---|
| P0.1 | L'APK conteneva il profilo personale precompilato (1.4.0, 1.5.0) | Preset tolto dall'app e dalla firma; onboarding sempre vuoto | `check_public_apk.py` sull'APK di CI (debug e release) e sull'APK firmato consegnato | «APK PUBBLICO OK» | Gli APK 1.4.0/1.5.0 già consegnati restano con il preset: non condividerli |
| P0.1 | Prima installazione / aggiornamento | — | Onboarding vuoto (tutti i test partono da `pm clear`); `UpgradeVerify`: 1.5.0 → 1.6.0 | Conservati profilo, sedute, serie, programma attivo, palestre | Non provato sul telefono reale (NV) |
| P0.2 | Il coach poteva contattare il servizio senza le garanzie dichiarate | Trasporto sostituibile; payload confrontato con il testo del consenso | Finto servizio: 0 richieste senza consenso, dopo la revoca e per il dolore; 1 richiesta con consenso, senza nome, altezza, peso né Health Connect; timeout → coach locale | Superato (unit test) | Servizio reale non chiamato (nessuna chiave nel repository) |
| P0.2 | Codice a barre online senza consenso | — | Ricerca senza consenso → `NeedsConsent`, nessuna rete | Superato (unit test) | Fotocamera non aperta nei test (NV) |
| P0.2 | Backup: password errata, file incompleto | — | Password errata, file a metà, file vuoto: rifiutati, storico intatto; giro completo backup e ripristino offline | Superato (unit test + emulatore) | Selettore cartella e backup automatico reale: NV |
| P0.2 | Notifiche e Health Connect | Nessuna riprogettazione | L'app funziona con il permesso notifiche negato (test di robustezza) | Superato solo per il caso «negato» | Flussi di sistema Health Connect e notifiche: NV |
| P0.3 | Immagini di un altro esercizio mostrate come guida | Guida solo con immagini proprie; «Vedi una variante correlata» con avviso | Revisione delle 55 coppie (`RIMANDI_IMMAGINI.md`); codice: la guida non legge più il file dei simili | Tutte le 55 fuori dalla guida | Revisione di un professionista: NV |
| P0.4 | Esclusioni non applicate ovunque | Esclusioni anche nella mobilità; «Salta questo esercizio» se non ci sono alternative | Generatore, sostituzione e coach già coperti da test; `SWAP` sull'emulatore | Superato | — |
| P1 | Oggi: azione principale lontana dal pollice; ripresa poco chiara | Barra in basso con stati: nessun piano, allenamento, riposo, seduta aperta, fatto | `PATH RESUME` (1 tocco da Oggi alla serie); `MOBILITY`; caratteri 100/150/200 % chiaro e scuro: «Inizia allenamento» visibile | Vedi la CI 1.6.0 qui sotto | Pollice reale su 6,9″: NV |
| P1 | Serie: tastiera che copre, decimale, doppio tocco | «Salva serie»; Ultima volta sopra la Proposta; virgola; Fatto chiude; `imePadding` | `PATH KEYBOARD`, `SAVE` (42,5 kg), `DOUBLE_TAP` (1 serie), `EDIT` | Vedi la CI 1.6.0 qui sotto | Samsung Keyboard: NV |
| P1 | Recupero | ±15 s e Salta, anche nella notifica; Annulla coerente | `PATH REST`, `UNDO`, `LOCK`; morte del processo con ripresa | Vedi la CI 1.6.0 qui sotto | One UI con schermo bloccato: NV |
| P1 | Riepilogo con percentuali poco interpretabili | Confronto per esercizio solo se confrontabile; «Prima seduta registrata»; link allo storico | Unit test `bestSetComparisonOnlyWhenComparable`; `PATH SUMMARY` | Vedi la CI 1.6.0 qui sotto | — |
| P2 | Prestazioni | — | Solo l'avvio a freddo su emulatore (smoke) | Misura indicativa | Macrobenchmark / profiler: NV |
| P2 | Test con 5 persone | Protocollo pronto | — | NV | Da fare (`PROTOCOLLO_TEST_UTENTI.md`) |
| P2 | Metriche beta e regole Play | Criteri e soglie | — | Ipotesi | `BETA_CRITERI.md` |

## Valutazione
**Non è un 10/10**: restano punti NV (telefono reale, utenti reali, revisione professionale delle immagini, prestazioni, TalkBack, flussi di sistema). Il brief chiede 10/10 solo con tutti i criteri soddisfatti, quindi la decisione è una **beta privata** (`BETA_CRITERI.md`) e non il lancio.
