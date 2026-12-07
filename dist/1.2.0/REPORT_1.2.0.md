# FitPilot AI 1.2.0 – Report di rilascio

Obiettivo: «Apro l'app, so cosa allenare, avvio la seduta, registro le serie e capisco se miglioro».

- **Versione**: 1.2.0, versionCode **10200** (1.1.0 = 10100).
- **APK**: `dist/FitPilot-AI-v1.2.0.apk` (20.147.213 byte), non incluso nel repository (`dist/*.apk` è escluso da git).
- **SHA-256**: `565d564d54d898db3cff070e1389fedd96d6c8982363637c5689dccf0c3a3fe1`
- **Firma**: APK Signature Scheme v2 con la **chiave esistente** (stessa usata per 1.0.0 e 1.1.0).
  - Impronta del certificato SHA-256: `6D:B8:C1:06:BB:98:DA:DF:83:7F:06:A9:EF:44:1B:FD:F8:32:A4:5A:05:20:7E:1E:AE:B4:52:C0:E3:BB:5F:6A`
  - L'impronta è identica a quella di `FitPilot-AI-v1.1.0.apk`, verificata con apksig.
  - Non è stata generata alcuna nuova chiave.
- **Build**: GitHub Actions, run 47849450888, commit `7db6def` (APK non firmato), firmato localmente con `fitpilot/tools/signing/release.sh`.
- **Database**: nessuna migrazione. Lo schema è invariato; le nuove modalità di registrazione usano le colonne esistenti.

**Samsung reale non verificato.** Tutte le prove automatiche sono state eseguite su emulatore Android 14 (API 34, Pixel 6) in CI. Nessuna prova è stata fatta su un dispositivo fisico.

## Commit (dalla 1.1.0, `b038068`)
| Commit | Contenuto |
|---|---|
| `fdf3681` | Upgrade Kit, icone Lucide, immagine di benvenuto WebP, piano media esercizi revisionato |
| `654e626` | Serie assistite escluse dal volume; sessione attiva per profilo; registrazione e annullamento transazionali |
| `5952d5d` | 3 schede (Oggi, Piano, Progressi), nuova Oggi, schermata allenamento focalizzata, registrazione per modalità, immagini offline |
| `a6d5342` | Onboarding in 4 schermate; azioni del Piano; controlli CI (aggiornamento, offline, notifiche negate, morte del processo, scala caratteri); versione 1.2.0 |
| `ab76554` | Test strumentali: import mancante |
| `36281a8` | Errori in salvataggio serie e fine seduta gestiti senza crash; documenti 1.2.0 |
| `7db6def` | CI: cartella screenshot per le prove di robustezza |

## Verifiche eseguite (risultati misurati)
| Verifica | Esito | Dettaglio |
|---|---|---|
| Build debug e release | ✅ | Job «Build, lint, unit tests, APKs» riuscito |
| Test unitari engine | ✅ | 104 test, 0 falliti |
| Test unitari app | ✅ | 5 test (incluso lo scenario completo del livello dati), 0 falliti |
| Lint | ⚠️ non bloccante | 29 errori e 119 avvisi. Tutti i 29 errori sono `ProduceStateDoesNotAssignValue`, falsi positivi: il codice assegna `value =` nella lambda. Lo stesso schema era già presente in 1.1.0 |
| E2E su emulatore | ✅ | EndToEndTest, UiTour (tema chiaro e scuro), UsabilityMetricsTest |
| 1 tocco per avviare la seduta | ✅ | Misurato 1 tocco; pulsante visibile senza scorrere |
| 1 tocco per registrare una serie | ✅ | Misurato 1 tocco, con carico e ripetizioni precompilati |
| Recupero automatico | ✅ | 0 tocchi |
| Prestazione precedente visibile | ✅ | 0 tocchi |
| «Attrezzo occupato» (Cambia esercizio) | ✅ | Pulsante visibile, 1 tocco per aprire le alternative e 1 per scegliere. Non c'è una misura automatica della scelta |
| Funzioni secondarie | ✅ | Tutte raggiungibili in ≤ 2 tocchi (obiettivo ≤ 3) |
| Aree di tocco | ✅ | ≥ 48 dp, 0 conflitti |
| Aggiornamento da 1.1.0 | ✅ | CI installa la 1.1.0, esegue il suo E2E, installa la 1.2.0 sopra: profilo e 1 seduta completata conservati |
| Modalità aereo + notifiche negate | ✅ | Condizioni rilevate dal test: rete assente=true, permesso notifiche=false. Serie registrata, recupero avviato, immagine `barbell_back_squat` decodificata offline (256×256), seduta salvata |
| Backup/ripristino reale | ✅ | Scrittura su file, cancellazione di tutti i dati, ripristino dal file: 1 seduta e 1 serie identiche |
| Morte del processo | ✅ | `am force-stop` a seduta attiva: sessione, 2 serie e fine del recupero intatte, «Riprendi allenamento» funziona |
| Scala caratteri 100/150/200 %, tema chiaro e scuro | ✅ | 6 esecuzioni. «Inizia allenamento» e «Serie completata» visibili senza scorrere in tutte |
| Avvio a freddo (release) | ℹ️ | 1583–2021 ms su 5 avvii (emulatore) |
| TalkBack | ❌ non eseguito | Etichette e contentDescription presenti e controllati nei test Compose, ma nessuna prova con il lettore di schermo reale |
| Telefono Samsung reale | ❌ non eseguito | **Samsung reale non verificato** |
| Prova pilota 5 persone | ❌ non eseguita | Solo il piano: `PROVA_PILOTA_5_PERSONE.md`. Nessun risultato |

## Problemi visti negli screenshot
- **Font 200 %, schermata allenamento**: il pannello di inserimento copre in parte la riga «Serie 1 di 4» e la tabella serie. Le azioni principali restano visibili e funzionanti.
- **Oggi**: i chip del tempo disponibile (Completa/20/30/45/60) a destra escono dallo schermo e vanno scorsi in orizzontale.

## Requisiti del prompt
**Soddisfatti (verificati su emulatore)**
- Kit validato.
- Icone Lucide (ISC) come unica famiglia.
- Immagine di benvenuto decorativa.
- Immagini esercizi RepDB: 224 esercizi approvati e 432 file, con Posizione A/B, crediti e uso offline. Fallback testuale per 98 esercizi.
- 3 schede più avatar per Profilo e impostazioni.
- Onboarding in 4 schermate.
- Nuova Oggi: cosa allenare, tempo disponibile ricordato, anteprima esercizi, «Perché questi esercizi?».
- Schermata allenamento: «Esercizio X di N», «Serie k di n», «Ultima volta», «Suggerito oggi», «Come si esegue».
- Registrazione per modalità:
  - carico e ripetizioni;
  - corpo libero;
  - assistenza in kg (esclusa dal volume);
  - elastico;
  - tempo;
  - trasporto con carico e distanza facoltativi;
  - cardio con distanza;
  - corda con numero di salti.
- Annullamento, ripristino e modifica delle serie senza duplicazioni.
- «Ho meno tempo» (10/15/20/30 minuti, mantiene l'esercizio in corso e l'ordine).
- «Avverto dolore», separato da «Ho meno tempo».
- Fine seduta con «Termina e salva» / «Interrompi e riprendi più tardi».
- Timer che sopravvive alla morte del processo.
- Esportazione e ripristino reali.
- Stati vuoti onesti.
- Due alternative di design documentate in `ALTERNATIVE_DESIGN.md`. Sono wireframe scritti, non implementati.

**Bloccanti per la pubblicazione**
1. Prova su telefono reale (Samsung) con `CHECKLIST_TELEFONO.md`.
2. Prova con TalkBack reale.
3. Prova pilota con 5 persone, secondo il piano.
4. Revisione professionale (chinesiologo o fisioterapista) di immagini, istruzioni, sostituzioni e regole sul dolore.
5. I due problemi di layout descritti sopra (font 200 % e chip del tempo).
6. Requisiti degli store:
   - informativa privacy pubblicata;
   - modulo Data safety;
   - firma tramite Play App Signing (AAB);
   - target SDK (oggi 35) da verificare rispetto al requisito Play al momento della pubblicazione;
   - verifica della licenza RepDB per la distribuzione commerciale.
7. Health Connect, scanner a codici a barre e coach generativo non verificati con permessi, fotocamera e API reali.

## Note su dati e sicurezza
- Nessun dato personale, chiave API o credenziale nel repository o nei log.
- I test usano un profilo sintetico.
- Le immagini RepDB non sono nel repository: vengono importate in CI da un commit fisso e sono incluse solo nell'APK.
- Per lo stesso motivo gli screenshot con miniature degli esercizi non sono pubblicati nel repository.

## Aggiornamento 1.2.1 (versionCode 10201)
Motivo: sul telefono icone e immagini risultavano poco visibili e l'app difficile da usare.

- **APK**: `FitPilot-AI-v1.2.1.apk`, SHA-256 `08f054f777c4e280ce4c386c79879c501425b9af304f812f9291deab5ba83ec3`, stessa chiave (certificato `6D:B8:…:BB:5F:6A`).
- **Build**: run CI 47884282218, commit `6132249`.
- **Modifiche**:
  - immagini grandi A/B nell'allenamento;
  - immagini nella scheda Oggi, in libreria e in «Cambia esercizio»;
  - pittogramma al posto del vuoto quando manca la foto;
  - griglie di icone in Piano e Progressi;
  - menu del Profilo in alto;
  - azioni in basso a riquadri («Termina» visibile anche al 200 %).
- **Verifiche ripetute su emulatore, tutte superate**:
  - 13 test strumentali;
  - metriche di usabilità (1 tocco avvio, 1 tocco serie, funzioni ≤ 2 tocchi);
  - aggiornamento, offline + notifiche negate, morte del processo;
  - caratteri 100/150/200 % in tema chiaro e scuro.
- **Ancora da fare**: Samsung reale non verificato, TalkBack non provato, prova pilota non eseguita.
