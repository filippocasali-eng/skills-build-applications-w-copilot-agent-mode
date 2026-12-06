# Firma dell'APK e custodia della chiave

## Principi
- La chiave di rilascio **non** entra mai nel repository, nella CI, nei log o negli archivi sorgente.
- La CI pubblica produce solo l'APK release **non firmato**; per lo smoke test su emulatore firma una copia con una chiave usa-e-getta generata e distrutta nel job.

## Procedura locale
1. Keystore PKCS12 dedicato in `fitpilot/signing/fitpilot-release.p12` (cartella in `.gitignore`), alias `fitpilot`, RSA 4096, validità 30 anni.
2. Password generata casualmente, conservata in `fitpilot/signing/PASSWORD.txt` (ignorata) e consegnata al proprietario separatamente.
3. Scarica l'APK non firmato dalla release draft della CI.
4. `python3 tools/signing/inject_and_align.py in.apk aligned.apk assets/profile_preset.json=personal/profile_preset.json` — inserisce il preset, rimuove firme preesistenti, allinea le entry non compresse.
5. `KS_PASS=… java -cp apksig.jar:. SignApk sign aligned.apk dist/FitPilot-AI-v1.0.0.apk signing/fitpilot-release.p12 fitpilot` — firma APK Signature Scheme v2 (sufficiente con minSdk 26; la v1 JAR serve solo sotto Android 7). Su JDK 17+ servono `--add-exports java.base/sun.security.{x509,pkcs,util}=ALL-UNNAMED`.
6. `java -cp apksig.jar:. SignApk verify dist/FitPilot-AI-v1.0.0.apk` — verifica schemi e impronta SHA-256 del certificato.

## Custodia
- Conserva **due copie offline** del keystore (es. chiavetta cifrata + gestore password). Senza la stessa chiave non è possibile installare aggiornamenti sopra la versione esistente.
- Non inviare il keystore via chat o email in chiaro; non caricarlo su cloud non cifrati.
- In caso di compromissione: genera una nuova chiave, disinstalla la vecchia app dopo un backup completo, installa la nuova build e ripristina il backup.
