# Bilancia Fit – app Android per la bilancia Deik

App nativa Android (Kotlin + Jetpack Compose) che sostituisce l'app "DEIK FIT", non più disponibile, per le bilance Bluetooth Deik **FG830LB / FG220LB** e per molte bilance compatibili.

## Installazione
1. Dal telefono apri la pagina della release **bilancia-fit-latest** del repository e scarica `BilanciaFit.apk`.
2. Aprilo. Android chiede di consentire l'installazione da questa fonte: conferma.
3. Avvia **Bilancia Fit** e crea il profilo.

Le versioni future si installano sopra questa (stessa chiave di firma), senza perdere i dati.

## Funzioni
- **Pesata Bluetooth automatica**: protocolli standard (Weight Scale / Body Composition) e protocolli dei produttori, imparati in una calibrazione da fare una sola volta. Funziona sia con le bilance che si collegano al telefono sia con quelle che trasmettono il peso senza collegarsi.
- **Composizione corporea**: BMI, grasso, massa muscolare, acqua, ossa, grasso viscerale, metabolismo basale, età metabolica, con fasce BASSO / NORMALE / ALTO.
- **Punteggio corpo** da 0 a 100 e figura che si riempie in base al grasso.
- **Andamento**: grafici interattivi a 7 giorni, 30 giorni, 3 mesi, 1 anno e su tutto lo storico, con linea di tendenza e obiettivo.
- **In breve**: ritmo settimanale, data prevista per raggiungere l'obiettivo, giorni consecutivi di pesata.
- **Più profili**, con riconoscimento automatico di chi sale sulla bilancia.
- **Profilo bimbo**: ti pesi da solo, poi con il bimbo in braccio, e l'app calcola la differenza.
- Due **promemoria** al giorno, esportazione CSV, backup e ripristino, tema chiaro o scuro, kg / lb / stone.
- **Bilancia demo** per provare l'app, e un registro diagnostico Bluetooth.
- Nessun account, nessun server: i dati restano sul telefono.

## Struttura
- `engine/`: logica in Kotlin puro (formule, decodifica dei protocolli, tendenze), con test unitari.
- `app/`: app Android (Compose, Room, DataStore, WorkManager, Bluetooth LE).
- CI: `.github/workflows/bilancia-fit-android.yml` esegue i test, compila l'APK, prova l'intero percorso su un emulatore Android con screenshot e pubblica l'APK.

## Formule
Sun et al. 2003 (massa magra dall'impedenza), Deurenberg 1991 (grasso senza impedenza), Katch-McArdle (metabolismo basale), Gallagher 2000 (fasce di grasso). Sono stime, non un dispositivo medico.
