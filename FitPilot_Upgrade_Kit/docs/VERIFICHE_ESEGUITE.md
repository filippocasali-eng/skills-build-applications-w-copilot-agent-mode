# Verifiche eseguite prima della consegna

Data: 7 dicembre 2026. Ambito: file, importatore e asset del kit. Nessun accesso al repository Android o all'APK dell'utente.

## Prove funzionali degli script

| Controllo | Esito |
|---|---|
| manifest structure and IDs | PASS |
| UI installer dry run | PASS |
| UI installer copies 33 assets/notices | PASS |
| UI installer repeat is idempotent | PASS |
| UI installer refuses overwrite | PASS |
| Unapproved exercise media cannot publish | PASS |
| Approved test fixture publishes only selected exercise | PASS |
| Published fixture repeat is idempotent | PASS |
| Exercise publisher refuses conflicting application file | PASS |
| Exercise publisher rejects altered staged media | PASS |
| Manifest destination traversal rejected | PASS |

Le prove sono state eseguite in moduli Android fittizi, con file AndroidManifest.xml minimo. La prova di pubblicazione ha usato una copia del manifest con una sola approvazione di test; il manifest consegnato conserva tutti i 322 record con releaseApproved=false. Nessun dato dell'app dell'utente è stato modificato.

## Download e media

- 435 file scaricati per 229 abbinamenti candidati: zero errori di download.
- 435 SHA-256 confrontati con le ricevute: zero discrepanze.
- Tutti i 435 WebP decodificati: dimensioni 512 × 512; 7.606.292 byte complessivi.
- Fonte fissata al commit 240f80216db18050f19d9cd8402ca126476d2b96; catalogo e licenza controllati tramite hash.
- Ispezione visiva iniziale: 26 immagini dei 13 fondamentali. Non equivale a revisione tecnica professionale e non convalida gli altri abbinamenti.
- Copertura: 322 ID nel manifest; 229 candidati da approvare; 93 irrisolti. Nessun media candidato attivato automaticamente.
- I file RepDB sono stati usati per queste prove ma non riconfezionati nello ZIP: lo script li recupera direttamente nel progetto.

## File del kit

- Inventario originale preservato; corrispondenza tra i suoi 322 ID e il manifest verificata.
- 31 SVG e 31 XML VectorDrawable analizzati; i sorgenti SVG hanno checksum registrati. La compilazione Android delle risorse resta da eseguire nel progetto.
- PNG originale con trasparenza presente; solo uso decorativo.
- Anteprima PDF di due pagine generata, renderizzata e ispezionata visivamente. Mostra mockup con dati di esempio, non screenshot del prodotto finale.
- Checksum SHA-256 dei file distribuiti; validazione del kit e verifica CRC dello ZIP. Archivio estratto in una cartella separata e validatore eseguito sulla copia estratta prima della consegna.
- Nessun catalogo esterno completo, immagine RepDB, cache Python o file temporaneo incluso nello ZIP.

## Verifiche ancora necessarie sull'app

Build Gradle, lint, test unitari/strumentali, migrazioni database, timer in background, accessibilità, prove offline, firma e installazione APK, aggiornamento conservando lo storico, memoria e dimensione APK, test su Samsung e usabilità con persone reali. Il prompt richiede queste attività e impone di dichiarare i blocchi.

Nessun test di questo kit dimostra assenza di bug nell'app, sicurezza clinica dei programmi o successo commerciale. La completezza riguarda l'incarico e i materiali consegnati, non una certificazione dell'app.
