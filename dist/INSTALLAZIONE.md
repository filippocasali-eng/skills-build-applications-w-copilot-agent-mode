# Installazione di FitPilot AI 1.5.0

**Aggiornamento dalla 1.4.0, 1.3.x, 1.2.x, 1.1.0 o 1.0.0**: apri `FitPilot-AI-v1.5.0.apk` (versionCode 10500) e tocca *Aggiorna*. Non disinstallare la versione precedente:
la firma è la stessa (impronta certificato SHA-256 `6D:B8:C1:06:…:BB:5F:6A`) e i dati (profilo, allenamenti, misure, nutrizione) restano. Per sicurezza puoi fare prima un backup da
Profilo › Backup ed esportazione.

**Prima installazione**:

1. Copia `FitPilot-AI-v1.5.0.apk` sul telefono (o scaricalo direttamente dal telefono).
2. Apri il file dal gestore file o dai download. Android chiederà di **consentire l'installazione da questa fonte**: abilitala per l'app da cui stai aprendo il file (es. "I miei file" su Samsung o Chrome).
3. Tocca **Installa**. Se compare Play Protect, scegli *Installa comunque*: l'app non proviene dal Play Store, è firmata con una chiave dedicata.
4. Apri FitPilot AI: l'onboarding ha 4 schermate. Controlla ogni passaggio, **conferma il livello di esperienza** e verifica la limitazione alla spalla destra (rimuovila se non presente).
5. Consenti le notifiche per timer di recupero e promemoria (l'app funziona anche se le neghi: il recupero resta visibile in app).

Requisiti: Android 8.0 (API 26) o successivo. Per l'integrazione Health Connect serve l'app Health Connect (integrata da Android 14).

Verifica integrità: confronta lo SHA-256 del file con `SHA256SUMS.txt`.

Aggiornamenti futuri devono essere firmati con **la stessa chiave** (vedi `docs/SIGNING.md`); altrimenti serve disinstallare, perdendo i dati non salvati in backup.

Se Android segnala "conflitto con un pacchetto esistente", **non disinstallare**: fai prima un backup e segnala il problema.
Dopo l'installazione segui `1.2.0/CHECKLIST_TELEFONO.md`.
