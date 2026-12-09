# Installazione di FitPilot AI 1.6.0

File: `FitPilot-AI-v1.6.0.apk` (versionCode 10600). Lo SHA-256 è in `SHA256SUMS.txt`, alla prima riga.

## Aggiornamento dalla 1.5.0 o da versioni precedenti

1. Per sicurezza, fai prima un backup da Profilo › Backup ed esportazione.
2. Apri `FitPilot-AI-v1.6.0.apk` e tocca *Aggiorna*. **Non disinstallare** la versione precedente.

La firma è la stessa: impronta del certificato SHA-256 `6D:B8:C1:06:…:BB:5F:6A`. Il database non cambia, quindi restano profilo, allenamenti, serie, programma, palestre, misure e nutrizione. L'aggiornamento dalla 1.5.0 è provato su emulatore: profilo, sedute completate, serie, programma attivo e palestre sono stati conservati.

Se Android segnala «conflitto con un pacchetto esistente», **non disinstallare**: fai un backup e segnala il problema.

## Prima installazione

1. Copia l'APK sul telefono e aprilo dal gestore file. Android chiederà di consentire l'installazione da quella fonte (su Samsung: «I miei file»).
2. Tocca **Installa**. Se compare Play Protect, scegli *Installa comunque*: l'app non viene dal Play Store ed è firmata con una chiave dedicata.
3. L'onboarding parte **vuoto**: dalla 1.6.0 l'APK non contiene più alcun profilo precompilato. Inserisci i tuoi dati; restano solo sul telefono.
4. Le notifiche servono per il timer di recupero. Se le neghi, l'app funziona lo stesso e il recupero resta visibile sullo schermo.

Requisiti: Android 8.0 (API 26) o successivo. Health Connect è facoltativo (su Android 14 è integrato).

## Importante sulle versioni precedenti

Gli APK 1.4.0 e 1.5.0 consegnati in precedenza contenevano il profilo personale precompilato. Il controllo `tools/release/check_public_apk.py` lo rileva. **Non condividere quei file**: da far provare ad altre persone c'è solo la 1.6.0, che il controllo dichiara «APK PUBBLICO OK».

Dopo l'installazione segui la prova di 5 minuti in `1.6.0/VERIFICA_S25_ULTRA.md`.

Gli aggiornamenti futuri vanno firmati con **la stessa chiave** (vedi `docs/SIGNING.md`). Con una chiave diversa bisognerebbe disinstallare l'app, e si perderebbero i dati non salvati in un backup.
