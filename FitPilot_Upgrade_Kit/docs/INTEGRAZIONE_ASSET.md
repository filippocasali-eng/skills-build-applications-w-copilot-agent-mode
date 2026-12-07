# Integrazione degli asset

## Icone
Le 31 icone SVG Lucide sono state convertite in VectorDrawable Android da 24 dp, mantenendo contorni da 2 unità e terminali arrotondati. Usa `Icon(painterResource(...), contentDescription=..., tint=...)` o l'equivalente del progetto. Le risorse non portano colori di stato incorporati: usa i token semantici Compose. Un'icona da 24 dp non implica un target tattile da 24 dp: il contenitore resta almeno 48 dp, con comandi palestra più grandi.

Mappatura consigliata: Oggi=calendar_days; Piano=dumbbell; Progressi=chart_no_axes_combined; profilo=user_round; recupero=timer; sostituzione=repeat_2; storico=rotate_ccw; conferma=check; annulla=undo_2. Tutti i nomi risorsa hanno prefisso `ic_fp_`. Evita mescolare stili di icone nello stesso flusso. Il codice native esistente può essere riutilizzato quando più appropriato.

La licenza completa è inclusa in `licenses/LUCIDE_LICENSE.txt`; conserva i relativi avvisi. SVG e XML sono lo stesso set in due formati, non 62 icone diverse.

## Immagine originale
`assets/brand/fitpilot_welcome.png`: 1536 × 1024, PNG RGBA. Generata per questa consegna con image generation; nessuna immagine RepDB è stata usata come riferimento. Il file originale è conservato senza elaborazioni. È decorativo: attrezzatura, non dimostrazione di esercizio. Usare con `ContentScale.Fit`, contenitore limitato e decodifica campionata per evitare bitmap sovradimensionate. Non usarlo come icona launcher, demo o sfondo dietro campi di input. Descrizione accessibile nulla se ridondante con il contenuto testuale.

## Immagini degli esercizi
Fonte proposta: https://github.com/RepDB/exercise-dataset ; commit e hash sono nel manifest. La licenza è consultabile alla fonte e controllata dall'importatore. Uso in-app con attribuzione; nessuna redistribuzione come dataset, nessuna elaborazione generativa di queste immagini e nessun campione premium. Per questo lo ZIP non include i file RepDB o il loro catalogo.

L'importatore non tocca i dati del catalogo FitPilot e non modifica il database. Scarica i candidati in `build/fitpilot-media-review`, crea una ricevuta con SHA-256 e una galleria. Solo `publish` copia i record esplicitamente approvati nell'area assets dell'app. `manifest.json` runtime è una mappa per exerciseId e deve essere usato dal caricatore locale: costruire una lookup O(1), non scandire il file a ogni ricomposizione. Decodificare fuori dal percorso critico, dimensionare e memorizzare le immagini; usare la soluzione già presente se adeguata.

L'ordine `start/peak` della fonte non è necessariamente quello di esecuzione. Non produrre GIF da due immagini e presentarle come filmati. Nessun ritaglio che elimini attrezzo o parti del corpo. Conservare il fondo originale anche nel tema scuro, dentro una superficie discreta; non servono versioni anatomiche inventate per ogni tema.

Per modifiche future a media già pubblicati, lo script rifiuta sovrascritture differenti. È una protezione contro una sostituzione silenziosa: dopo aver revisionato la nuova versione, effettuare un merge deliberato, aggiornando manifest e ricevuta. Il comando non promette una transazione multi-file in caso di interruzione del sistema: è un'importazione di sviluppo da completare e validare prima della build.

## Copertura
Leggere `coverage_summary.json` e `coverage.csv`. Le voci irrisolte sono in `unresolved_media.json`. Non ridurre automaticamente il catalogo o cambiare i piani per far sembrare completa la copertura. Per un media mancante mostrare una scheda testuale curata, senza omino generico spacciato per tecnica e senza spazi vuoti. Risolvere prima tutti gli esercizi effettivamente proposti dal piano iniziale del target, poi ampliare.

## Carico e risorse
I 435 file potenziali sono solo i media selezionati dal manifest. Non scaricare il catalogo intero nell'APK, non includere gallerie di debug, non introdurre account o rete nel percorso di allenamento. Misurare dimensioni dell'APK e memoria dopo integrazione. Le immagini restano opzionali rispetto alla registrazione: un errore di decodifica non deve perdere o bloccare una serie.
