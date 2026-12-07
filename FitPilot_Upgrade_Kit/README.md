# FitPilot — Upgrade Kit

Un unico incarico per rivedere piano, semplicità, grafica e affidabilità dell'app Kotlin/Compose esistente.

## Come usarlo
1. Estrai questa cartella nella radice del progetto, fuori da `src`.
2. Apri Claude Code nel progetto esistente.
3. Incolla il contenuto di `PROMPT_FINALE.txt`, oppure chiedi di leggerlo e applicarlo integralmente.
4. Non lanciare anche i vecchi prompt di redesign: questo li sostituisce.

## Contenuto reale
- 31 icone Lucide in SVG e 31 equivalenti Android VectorDrawable XML; licenza inclusa.
- 1 PNG originale con trasparenza, generato per la schermata introduttiva; nessuna dimostrazione anatomica generata.
- Token di design e testi italiani proposti, allineati al tema Ember & Graphite.
- Inventario originale dei 322 esercizi, manifest di copertura, 229 abbinamenti candidati e 93 voci da risolvere.
- Importatore di immagini dalla fonte direttamente nel progetto; i file esterni non sono riconfezionati nello ZIP.
- Script di copia degli asset UI senza sovrascrivere file differenti.
- Audit, confronto concorrenti, strumenti, regole di integrazione, report delle verifiche, controlli di accettazione e checksum.
- `PREVIEW.pdf`: tre schermate di direzione visiva, con dati dimostrativi. Non è l'app implementata.

## Stato delle verifiche
Download, checksum e decodifica riusciti su tutti i 435 media candidati. Gli 11 test funzionali degli script sono passati; dettagli in `docs/VERIFICHE_ESEGUITE.md`. Il controllo del pacchetto non sostituisce la compilazione e i test dell'app. Tutti i record `releaseApproved` sono inizialmente `false`: 13 coppie sono state ispezionate per identità visiva, non certificate per correttezza tecnica. Gli altri abbinamenti sono candidati da esaminare. Nessuna promessa di successo commerciale o revisione clinica.

## Comandi disponibili
Richiedono Python 3.9 o successivo. Sostituire `fitpilot/app` con il modulo reale.

```bash
python FitPilot_Upgrade_Kit/scripts/validate_kit.py
python FitPilot_Upgrade_Kit/scripts/install_ui_assets.py --app-module fitpilot/app --dry-run
python FitPilot_Upgrade_Kit/scripts/install_ui_assets.py --app-module fitpilot/app
python FitPilot_Upgrade_Kit/scripts/import_exercise_media.py validate
python FitPilot_Upgrade_Kit/scripts/import_exercise_media.py fetch --app-module fitpilot/app --selection core
python FitPilot_Upgrade_Kit/scripts/import_exercise_media.py fetch --app-module fitpilot/app --selection mapped
# Dopo revisione esplicita e aggiornamento dei releaseApproved:
python FitPilot_Upgrade_Kit/scripts/import_exercise_media.py publish --app-module fitpilot/app
```

Le immagini candidate e la galleria privata sono sotto `<modulo>/build/fitpilot-media-review/`. Non committare né distribuire quel catalogo. I soli media approvati vengono copiati in `src/main/assets/exercise_media/` per uso in-app. I file differenti già presenti causano uno stop esplicito: Claude deve esaminarli e fare un merge deliberato.
