# FitPilot AI — Ricerca di mercato (app di allenamento, coaching e nutrizione)

> Data di redazione e di accesso a tutte le fonti: **2026-12-06**.
> Documento redatto in italiano. Tutti i contenuti sono riassunti con parole proprie: nessun testo proprietario è stato copiato.

---

## 1. Metodologia

1. **Perimetro**: 30 prodotti indicati nel brief (tracker di forza, generatori di schede "AI", app di contenuti/video, app anatomiche, app nutrizionali, ecosistemi wearable).
2. **Strumenti**: motore di ricerca web (modalità "standard"). Il recupero diretto delle pagine (WebFetch) è stato **bloccato dall'ambiente** per `play.google.com`, `apps.apple.com` e `www.appbrain.com` (errore DNS dovuto alla policy di rete della sessione). Di conseguenza **ogni dato numerico deriva dagli estratti (snippet) restituiti dal motore di ricerca**, che citano la pagina sorgente indicata accanto al dato. Non è stato possibile aprire le pagine per verificarle riga per riga.
3. **Gerarchia delle fonti** (dalla più alla meno affidabile):
   1. pagine ufficiali (sito, help center, pagina prezzi del produttore);
   2. schede degli store (Google Play / App Store) — paese indicato quando noto;
   3. tracker di terze parti (AppFollow, Sensor Tower, chrome-stats, Grand-Screen, Bitrise, AppBrain);
   4. recensioni indipendenti (TechRadar, Tom's Guide, Garage Gym Reviews, Fortune, BarBend, DC Rainmaker, the5krunner);
   5. blog di concorrenti (SensAI, Hevy, Alpha Progression, Nutrola, Dr. Muscle, Arvo, Setgraph): **usati solo come segnale, mai come fonte autorevole**; sono marcati "[fonte concorrente]".
4. **Regole sui numeri**: per ogni numero (rating, n. recensioni, download, prezzo, ultimo aggiornamento) si riportano URL, data di accesso (2026-12-06) e paese dello store quando noto. Se il dato non è stato recuperato: **"non disponibile"**. Nessuna stima.
5. **Community (Reddit)**: le ricerche non hanno restituito thread Reddit leggibili; i giudizi "da community" provengono da aggregatori di recensioni e da riassunti di terzi. Sono quindi indicati come **segnali indiretti**.

## 2. Limiti della ricerca

- **Accesso automatizzato bloccato**: `play.google.com`, `apps.apple.com`, `www.appbrain.com` non raggiungibili dalla sessione (policy di rete). Per abilitarli occorre aggiungerli agli host consentiti dell'ambiente. Tutti i valori "store" sono quindi di seconda mano (snippet del motore di ricerca o tracker).
- **Reddit** non è stato raggiungibile in forma di thread: nessuna citazione diretta da r/fitness, r/weightroom, r/naturalbodybuilding.
- **Valori discordanti**: rating e numero di recensioni cambiano per paese e data; quando le fonti divergono sono riportate entrambe.
- **Prezzi**: variano per paese, valuta, coorte (paywall A/B) e data. I prezzi USD non sono convertibili in prezzi italiani; **i prezzi per lo store italiano non sono disponibili** salvo dove indicato.
- **Download**: Google Play pubblica solo fasce (es. "1 Mln+"); molti valori non sono stati recuperati.
- **Data di ultimo aggiornamento**: quasi sempre non disponibile (servirebbe la scheda store live).
- **Lingua italiana**: non è stato possibile verificare quali app supportino l'interfaccia in italiano.
- **"Fitness Coach"**: il nome è ambiguo (più app omonime); si riportano i candidati trovati senza scegliere arbitrariamente.

---

## 3. Analisi per app

Legenda campi: **Rating/recensioni**, **Popolarità/download**, **Ultimo aggiornamento**, **Prezzo**, **Free vs Premium**, **Algoritmo di personalizzazione**, **Gestione programma**, **Progressione carichi**, **Gestione fatica**, **UX allenamento / facilità d'uso / design**, **AI**, **Database esercizi**, **Statistiche**, **Wearable**, **Lodi / Critiche ricorrenti**, **Limiti**, **Elementi distintivi**, **Opportunità per FitPilot**.

### 3.1 Fitbod (generatore di schede adattivo)
- **Rating/recensioni**: Google Play 4,5 (pagina sviluppatore) — https://play.google.com/store/apps/developer?id=Fitbod ; AppBrain ~4,45 da ~29.000 valutazioni — https://www.appbrain.com/dev/Fitbod/ ; il sito ufficiale dichiara 4,8 (verosimilmente App Store) — https://fitbod.me/start/ . Trustpilot 3,5/5 su 34 recensioni — https://www.trustpilot.com/review/fitbod.me . Paese: non indicato.
- **Popolarità**: Google Play "1 Mln+" installazioni secondo AppBrain (URL sopra); il produttore dichiara "15M+ download" (fitbod.me, dato di marketing, piattaforme non specificate).
- **Ultimo aggiornamento**: non disponibile.
- **Prezzo (USA)**: 15,99 $/mese, 95,99 $/anno; piani Duo 159,99 $/anno e Family 359,99 $/anno; abbonati "legacy" 12,99 $/mese o 79,99 $/anno — https://help.fitbod.me/hc/en-us/articles/360004904714 e https://www.sensai.fit/blog/fitness-app-pricing-free-tier-comparison [fonte concorrente]. Prezzo Italia: non disponibile.
- **Free vs Premium**: prova gratuita limitata (3 allenamenti) poi abbonamento — https://www.thepricer.org/how-much-does-fitbod-cost/ .
- **Algoritmo**: genera ogni seduta a partire da obiettivo, attrezzatura, storico e **recupero per gruppo muscolare** (percentuale 0–100%; "fresco" = 80–100%; recupero completo in ~6 giorni secondo un articolo, fino a 7 in un altro; regolabile manualmente) — https://help.fitbod.me/hc/en-us/articles/360006269014-Muscle-Recovery , https://help.fitbod.me/hc/en-us/articles/360004429814-How-Fitbod-Creates-Your-Workout .
- **Statistiche**: punteggio di forza per muscolo ("mStrength", aggiornato settimanalmente) e punteggio complessivo sbloccato dopo ~3 allenamenti con copertura Push/Pull/Legs (help center, sezione "How Fitbod Works").
- **Lodi**: facilità, nessuna pianificazione richiesta, mappa recupero.
- **Critiche** (segnali indiretti): esercizi percepiti come casuali/troppi per gruppo muscolare, carichi suggeriti talvolta inadeguati, raccomandazioni generiche nelle prime settimane, problemi di fatturazione/disdetta — https://dr-muscle.com/fitbod-review-reddit/ [fonte concorrente], https://www.trustpilot.com/review/fitbod.me .
- **Limiti**: poco adatto a chi vuole seguire un programma periodizzato fisso; dipende dal cloud/account.
- **Distintivo**: mappa di recupero muscolare che guida la selezione degli esercizi.
- **Opportunità FitPilot**: unire la mappa di recupero a un **programma stabile** (mesociclo) invece di sedute sempre diverse; spiegare *perché* un carico è suggerito.

### 3.2 Gravl (GAINS AI, Australia)
- **Rating**: 4,9 su ~5,5K valutazioni App Store e 4,8 su ~16,8K recensioni Google Play secondo una recensione 2026 — https://www.sensai.fit/blog/gravl-app-review-2026 [fonte concorrente]; scheda App Store Sudafrica 4,3 su 6 valutazioni — https://apps.apple.com/za/app/id6450921637 .
- **Popolarità / ultimo aggiornamento**: non disponibili.
- **Prezzo**: USA 14,99 $/mese, 79,99 $/anno; UK 14,99 £/mese, 69,99 £/anno (+ trimestrale) — https://apps.apple.com/app/id6450921637 , https://apps.apple.com/gb/app/id6450921637 .
- **Free vs Premium**: download gratuito; piani completi, app Apple Watch e analisi in Premium.
- **Algoritmo**: piani basati su obiettivo, esperienza, attrezzatura e agenda; aggiustamento del massimale stimato tramite valutazione **Facile / Ideale / Difficile** dopo ogni esercizio; usa storico e dati di recupero.
- **AI**: controllo della tecnica via AI, importazione di allenamenti via AI, scansione fotografica dei range di peso delle macchine.
- **Contenuti**: 300+ video di esercizi scaricabili offline; messaggistica con coach.
- **Wearable**: sync bidirezionale Apple Health e Health Connect, export Strava, frequenza cardiaca da orologio; API pubblica.
- **Critiche**: prezzo percepito alto, poche opzioni di piano; un recensore lo considera simile a Fitbod — https://www.autonomous.ai/ourblog/gravl-app-review .
- **Opportunità**: il feedback a 3 livelli per esercizio è semplice e veloce: FitPilot può adottare un feedback analogo ma combinato con RIR opzionale.

### 3.3 Alpha Progression
- **Rating**: Android 4,79 su ~13.870 valutazioni (android-stats) — https://android-stats.com/d/com.alphaprogression.alphaprogression/reviews ; AppFollow 4,8 — https://apps.appfollow.io/android/alpha-progression-gym-tracker/com.alphaprogression.alphaprogression?country=mk ; il produttore dichiara 4,9 App Store / 4,8 Google Play a settembre 2026 — https://alphaprogression.com/en/glossary/alpha-progression (autodichiarato).
- **Download / ultimo aggiornamento**: non disponibili.
- **Prezzo**: USA 12,99 $/mese; Germania 12,99 €/mese, 79,99 €/anno — https://apps.apple.com/us/app/gym-workout-alpha-progression/id1462277793 . Prova 14 giorni sull'annuale (fonte concorrente).
- **Free vs Pro**: Pro sblocca generatore di piani, **raccomandazioni di progressione**, grafici; il free registra ma senza RIR né trend (secondo Hevy [fonte concorrente]) — https://www.hevyapp.com/?p=18340 .
- **Progressione**: raccomandazioni set-per-set; RIR registrabile e periodizzabile ma opzionale — https://alphaprogression.com/en/blog/reps-in-reserve .
- **Critiche**: UI/UX di periodizzazione e RIR migliorabile (recensioni Android, android-stats).
- **Opportunità**: progressione per set con RIR opzionale, ma con UI più semplice.

### 3.4 MacroFactor Workouts
- **Lancio**: gennaio 2026 — https://macrofactor.com/mm-jan-2026/ .
- **Rating**: Google Play mostra ~3,61K recensioni (scheda https://play.google.com/store/apps/details?id=com.sbs.train , valore medio non disponibile); tracker terzo 4,85 su ~2,1K — https://appgoblin.info/apps/com.sbs.train .
- **Prezzo (USD)**: 11,99 $/mese, 47,99 $/6 mesi, 71,99 $/anno; bundle con MacroFactor 89,99 $/anno — https://macrofactor.com/workouts/price/ , https://help.macrofactorapp.com/en/articles/393-how-macrofactor-subscriptions-and-bundles-work . Nessun piano gratuito, solo prova.
- **Algoritmo**: questionario (obiettivi, esperienza, attrezzatura) → programma; **progressione rule-based, dichiaratamente non generativa**; funziona anche su programmi creati dall'utente; può allargare il range di ripetizioni target — https://macrofactor.com/workouts/ .
- **Limiti al lancio**: nessun adattamento automatico tra nutrizione e allenamento (newsletter gen. 2026).
- **Critiche**: recensioni App Store miste sulla precisione della progressione; richieste per Apple Watch.
- **Opportunità**: conferma che un **motore a regole trasparente** è un posizionamento credibile — coerente con il coach locale di FitPilot. FitPilot può *integrare* nutrizione e allenamento (gap esplicito di MacroFactor al lancio).

### 3.5 Freeletics
- **Rating**: Google Play 4,2 su 257.164 recensioni (Grand-Screen, pagina datata ott. 2025) — https://grand-screen.com/apps/freeletics-fitness-workouts/ ; Trustpilot 3,3 (aggregatore) — https://ai-health-global.pages.dev/reviews/freeletics-review/ .
- **Download**: 36.719.061+ (Grand-Screen, Google Play, URL sopra).
- **Prezzo (USA)**: piani "Training Coach" 34,99–79,99 $ senza mensile — https://www.sensai.fit/blog/freeletics-review [fonte concorrente]; Germania 79,99 €.
- **Free vs Premium**: piano personalizzato del Coach AI solo a pagamento; scheda Google Play con etichetta "Contiene annunci" (stessa fonte).
- **AI**: coach che adatta ogni sessione al feedback dell'utente.
- **Critiche**: rinnovi automatici non notificati, rimborsi negati, difficoltà a saltare/riordinare allenamenti, piani percepiti ripetitivi — https://www.trustpilot.com/review/freeletics.com .
- **Opportunità**: trasparenza sugli abbonamenti; possibilità di **spostare/saltare** sedute senza "rompere" il piano.

### 3.6 Caliber
- **Rating / download / aggiornamento**: non disponibili.
- **Prezzo (USA, App Store)**: Caliber Plus 9 $/mese o 54 $/anno; Caliber Pro 19 $/mese o 49 $/3 mesi; "Supporter" 3 $/mese — https://apps.apple.com/us/app/caliber/id1482405410 . Coaching 1:1 ~196–200+ $/mese — https://www.garagegymreviews.com/caliber-app-review .
- **Free**: app completa senza pubblicità e senza coach; libreria 500–600+ esercizi, allenamenti illimitati.
- **Distintivo**: coaching umano via chat/video nei piani superiori.
- **Opportunità**: free tier generoso come leva di fiducia; FitPilot può offrire un coach locale gratuito.

### 3.7 JuggernautAI
- **Prezzo (USA)**: 34,99 $/mese — https://apps.apple.com/us/app/juggernautai/id1515756471 ; ~350 $/anno — https://garagegymreviews.com/juggernautai-review .
- **Rating / download / aggiornamento**: non disponibili.
- **Algoritmo**: autoregolazione basata su **RPE/RIR** set per set; può eliminare set se l'RPE è troppo alto; data di gara per il peaking; strumenti: riscaldamento, calcolo dischi, calcolatore RPE.
- **Critiche**: dipende dall'accuratezza dell'RPE dichiarato; costoso; recensioni App Store miste su bug.
- **Opportunità**: autoregolazione intra-seduta (rimuovere/aggiungere set) e **calcolatore dischi** sono funzioni a basso costo e alto valore.

### 3.8 Gymverse (Fitness22)
- **Rating**: 4,8 su ~162K valutazioni (App Store USA) — https://apps.apple.com/us/app/gymverse-gym-workout-planner/id1048454034 .
- **Prezzo**: listini incoerenti (es. "Gymverse Premium 119,99 USD", "Workout Premium 89,99 $"), stessa fonte.
- **Funzioni**: piani multi-settimana adattivi; ricerca esercizi per muscolo/attrezzo; HealthKit, Apple Watch, promemoria. Mappa muscolare dedicata: **non confermata**.
- **Critiche**: pianificazione settimanale rigida, video non disponibili offline.
- **Opportunità**: video/animazioni offline (FitPilot è offline-first).

### 3.9 FitnessAI
- **Rating**: 4,7 su ~55.000 valutazioni App Store (paese non indicato) — https://apps.apple.com/us/app/fitness-ai-gym-workout-planner/id1446224156 .
- **Prezzo (USA)**: 22,99 $/mese, 111,59 $/anno (stessa scheda); paywall variabile per coorte (aimojo.io).
- **Algoritmo**: serie/ripetizioni/carico suggeriti da storico personale + dataset aggregato (dimensione dichiarata variabile tra fonti); sale se il set è facile, scende se difficile.
- **Critiche**: casi di progressione "bloccata".
- **Opportunità**: spiegabilità e controllo manuale del suggerimento.

### 3.10 "Fitness Coach" (nome ambiguo)
Candidati trovati (nessuno selezionato come definitivo):
- *Fitness Coach: Fitness Planner* (Android) — 4,7 su 4.984 valutazioni, gratuita, ultimo aggiornamento settembre 2024 (AppFollow, Egitto) — https://apps.appfollow.io/android/fitness-coach-fitness-planner/com.gymworkout.fitnessbodybuilding.gymworkoutpro?country=eg .
- *Fitness Coach: Weight Loss* (LEAP, Google Play) — ~250K valutazioni totali, media non disponibile; gratuita con IAP e annunci — https://apptopia.com/google-play/app/fitnesscoach.workoutplanner.weightloss/about .
- *Fitness Coach – Workout Plan* (iOS, Luni) — 5,99 $/settimana (USA) — https://apps.apple.com/gb/app/fitness-coach/id1472638797 .
- **Nota**: abbonamenti settimanali e pubblicità sono il modello tipico di questa categoria "mass market"; utile come contro-esempio.

### 3.11 Centr
- **Prezzo (USA)**: 29,99 $/mese; annuale ~11,67 $/mese (~140 $/anno) — https://www.techradar.com/health-fitness/fitness-apps/centr-review ; prova 7 giorni (Google Play) — https://play.google.com/store/apps/details?id=com.centr.app .
- **Rating store**: non disponibile. Garage Gym Reviews 3,9/5 — https://www.garagegymreviews.com/centr-review .
- **Funzioni**: video forza/HIIT/yoga/pilates/boxe/meditazione, piani pasti e ricette.
- **Critiche**: poca interattività/accountability, personalizzazione pasti limitata, assistenza.
- **Opportunità**: integrare allenamento + nutrizione con accountability (check-in, streak non punitivi).

### 3.12 Hevy
- **Rating**: Google Play 4,9 su ~268.000 (al 21/09/2026, secondo https://aitoolsbakery.com/blog/hevy-review/ ); un altro estratto della scheda Play riporta 292K recensioni e "5 Mln+" download — https://play.google.com/store/apps/details?id=com.hevy ; Bitrise iOS 4,92 su 92,6K — https://bitrise.io/resources/tools/app-navigator/apps/ios/com.hevyapp.hevy . Produttore: "+10 milioni di utenti" (App Store).
- **Prezzo**: Pro 2,99 $/mese, 23,99 $/anno, 74,99 $ lifetime (prezzi indicati da Hevy; variano per store) — https://www.hevyapp.com/?p=18055 .
- **Free vs Pro**: free = log illimitato, libreria, timer, feed social; limiti free: 4 routine, 7 esercizi personalizzati, 3 mesi di storico statistiche — https://help.hevyapp.com/hc/en-us/articles/33106320824727 . Pro: statistiche complete, misure corporee extra, set per gruppo muscolare, "Hevy Trainer".
- **Wearable**: Wear OS e Apple Watch; Health Connect: **non confermato** nelle fonti trovate.
- **Rest timer**: durata predefinita per esercizio modificabile al volo, attivabile per esercizio (anche in superset) — fonte Hevy.
- **Critiche**: problemi di sync con Apple Health (guida di troubleshooting ufficiale), crash segnalati, social che aggiunge complessità.
- **Opportunità**: velocità di log e free tier generoso sono lo standard da eguagliare.

### 3.13 Strong
- **Rating**: media non disponibile; AppFollow riporta 41.173 valutazioni Android (pagina aggiornata 09/2024) — https://apps.appfollow.io/android/strong-workout-tracker-gym-log/io.strongapp.strong?country=sl .
- **Prezzo**: 4,99 $/mese o 29,99 $/anno (una scheda); "Strong PRO Forever" 79,99 $ (USA) e ~99,99 in altro store — https://apps.apple.com/app/id464254577 .
- **Free**: allenamenti illimitati ma **3 routine personalizzate**.
- **Health Connect**: annunciato con la versione 6.0 (in beta, data non disponibile) — snippet Similarweb.
- **Lodi**: essenzialità, velocità, affidabilità offline. **Critiche**: limite routine, prezzo, sync Apple Watch.

### 3.14 JEFIT
- **Prezzo (USA)**: Elite 12,99 $/mese, 69,99 $/anno (verificato da terzi su jefit.com il 04/10/2026) — https://www.positioniseverything.net/tools/jefit/ .
- **Database**: 1.400+ esercizi con video HD — https://apps.apple.com/us/app/id449810000 .
- **Elite (Google Play)**: "Adaptive AI Coach", dashboard analitica avanzata, libreria routine Elite — https://play.google.com/store/apps/details?id=je.fit .
- **Rating / download**: non disponibili.

### 3.15 Boostcamp
- **Rating**: App Store 4,9 su ~11K valutazioni — https://apps.apple.com/us/app/boostcamp-gym-workout-fitness/id1529354455 .
- **Prezzo**: Pro "da 4,99 $/mese", prova 7 giorni (sito ufficiale) — https://www.boostcamp.app/pro ; terze parti citano 14,99 $/mese o 59,99 $/anno.
- **Free**: libreria programmi e tracker gratuiti — https://www.boostcamp.app/is-boostcamp-free .
- **Pro**: programmi esclusivi, programmi personalizzati, **Auto Progression** (lineare, doppia progressione, aggiustamento per ripetizioni mancate), Strength Score, Muscle Tracker.
- **Critiche**: istruzioni dei programmi non sempre chiare (Fortune) — https://fortune.com/article/boostcamp-review/ .

### 3.16 StrengthLog
- **Rating**: Sensor Tower USA ~4,76 su ~46.700 (snapshot di versione precedente) — https://app.sensortower.com/api/ios/apps/1434229662?country=US .
- **Prezzo (USA)**: 11,49 $/mese, 25,49 $/3 mesi, 77,99 $/anno — https://apps.apple.com/us/app/id1434229662 .
- **Free**: log illimitato, esercizi personalizzati, PR, statistiche base, Apple Health; alcune fonti includono %1RM, RPE, RIR nel free (divergenza tra fonti).
- **Distintivo**: free tier molto generoso, contenuti formativi.

### 3.17 StrongLifts
- **Prezzo (USA)**: Pro mensile 11,99 $, trimestrale 29,99/99,99 $, annuale 59,99/199,99 $ (piani non etichettati) — https://apps.apple.com/us/app/stronglifts-5x5-workout/id488580022 .
- **Rating**: lo sviluppatore dichiara media 4,9 e 200.000+ recensioni a 5 stelle (autodichiarato).
- **Free**: **incremento automatico del carico** e **deload automatico** (anche dopo pause).
- **Critiche**: deload non sincronizzato tra Workout A/B; Pro percepito poco diverso dal free.
- **Opportunità**: deload automatico dopo inattività è una regola semplice da replicare nel motore locale.

### 3.18 RP Hypertrophy
- **Rating**: 4,3 su 220 valutazioni (App Store, paese non indicato, citato da recensione) — https://apps.apple.com/us/app/rp-hypertrophy/id1555614554 .
- **Prezzo**: USA 34,99 $/mese, 199,99 $/6 mesi, 299,99 $/anno (scheda 2025); Australia 59,99/mese, 499,99/anno (2026) — https://apps.apple.com/au/app/id1555614554 .
- **Algoritmo**: volume adattato settimana per settimana in base a **pump, indolenzimento e carico percepito**; mesocicli con deload; 45+ piani, 250+ video; "Meso Builder".
- **Critiche** (fonti concorrenti): costo, natura web-based/no offline, poco adatto ai principianti — https://dr-muscle.com/rp-hypertrophy-app-review/ .
- **Opportunità**: il **check-in di recupero** di FitPilot può adottare un questionario breve post-seduta (indolenzimento/pump/prestazione) e lavorare **offline**.

### 3.19 Gymshark Training
- **Prezzo**: gratuito, senza annunci né abbonamenti — https://support.gymshark.com/en-US/article/the-gymshark-training-app .
- **Rating**: 4,8 su 29,3K (terze parti) — https://mwm.ai/apps/gymshark-training-and-fitness/1139151320 ; Gymshark cita 4,8 su 8K (App Store, marzo 2024).
- **Funzioni**: 450+ allenamenti/piani; libreria 700+ movimenti; registrazione 1RM; Apple Health.
- **Critiche**: poca personalizzazione, nessuna community — https://www.tomsguide.com/wellness/fitness/gymshark-training-app-review-effective-workouts-for-free .

### 3.20 MuscleWiki
- **Prezzo**: gratuita con IAP; prova 30 giorni; "Promotional Package 19,99 $" (USA) — https://apps.apple.com/us/app/musclewiki-app/id1096827640 .
- **Rating**: 4,8 su 1,9K (versione 2.2.2, datato) — https://sourceforge.net/app/musclewiki-app/iphone/ .
- **Distintivo**: **mappa corporea interattiva** (tocchi un muscolo → esercizi); 1.600+ esercizi dichiarati (altre fonti 500–700); funzioni core offline.
- **Critiche**: schermata bianca dopo aggiornamento (recensione).

### 3.21 Muscle & Motion (Strength Training by M&M)
- **Prezzo**: Canada Individual Yearly 69,90 $, 3 mesi 59,99 $, Professional mensile 30,99 $; Australia Individual Yearly 79,90 $ — https://apps.apple.com/ca/app/id1302056349 , https://apps.apple.com/au/app/id1302056349 . USA: non disponibile.
- **Distintivo**: modello anatomico 3D, 1.200+ esercizi 3D con muscoli coinvolti, errori comuni.
- **Opportunità**: FitPilot può offrire una **mappa muscolare 2D originale** (SVG proprio) + indicazioni di errori comuni in italiano.

### 3.22 Nike Training Club
- **Prezzo**: gratuito, senza annunci (richiede account Nike) — https://www.whistleout.com/CellPhones/Apps/nike-training-club-app-review .
- **Rating**: 4,80 su ~280.000, versione 6.72.1 aggiornata 2026-05-19 (chrome-stats, non ufficiale) — https://chrome-stats.com/d/id301521403 .
- **Critiche**: login/logout e sync, ricerca/filtri limitati.

### 3.23 Fitness App: Gym Workout Plan (FITNESS ONLINE LLC, `fitness.online.app`)
- **Rating**: 4,7 su 67.481 recensioni (Grand-Screen) — https://grand-screen.com/apps/fitness-app-gym-workout-plan/reviews/ .
- **Download**: 5.000.000+ (AppBrain, sezione app correlate).
- **Ultimo aggiornamento**: 17/11/2024 (AppFollow, USA) — https://apps.appfollow.io/android/fitness-app-gym-workout-plan/fitness.online.app?country=us .
- **Prezzo**: gratuita (IAP non dettagliati).

### 3.24 MacroFactor (nutrizione)
- **Prezzo (USA)**: 11,99 $/mese, 47,99 $/6 mesi, 71,99 $/anno; nessun piano gratuito — https://apps.apple.com/us/app/-/id1553503471 .
- **Rating**: non disponibile.
- **Algoritmo**: stima del dispendio energetico da log alimentari + peso; aggiustamento dei target a check-in settimanale; approccio "neutro rispetto all'aderenza" (nessun rimprovero).
- **Opportunità**: coach nutrizionale non giudicante, check-in settimanale.

### 3.25 MyFitnessPal
- **Prezzo (USA)**: Premium 79,99 $/anno, Premium+ 99,99 $/anno — https://www.myfitnesspal.com/premium-plus .
- **Free vs Premium**: scansione barcode spostata nel Premium (più fonti terze); niente annunci solo nel Premium.
- **Rating**: non disponibile.
- **Opportunità**: barcode/ricerca alimenti gratuiti e offline sono un differenziatore.

### 3.26 YAZIO
- **Prezzo (Italia)**: PRO 6,99 €/mese, 29,99 €/anno — https://nutrola.app/it/blog/yazio-review-2026 [fonte concorrente].
- **Popolarità Italia**: 99.851 valutazioni su App Store Italia (dichiarato da YAZIO) — https://www.yazio.com/it/migliore-app-conta-calorie .
- **Funzioni**: 20+ piani di digiuno, 3000+ ricette, registrazione foto con AI (PRO).
- **Critiche**: paywall aggressivo sui macro (fonte concorrente); design recente meno usabile (recensione App Store).

### 3.27 Cronometer
- **Prezzo (USA)**: Gold 10,99 $/mese o 59,99 $/anno — https://fortune.com/article/cronometer-review/ .
- **Funzioni**: fino a 84 nutrienti; Gold: timer digiuno, import ricette, grafici personalizzati.
- **Rating**: 4,77 App Store (AlternativeTo) — https://alternativeto.net/software/cron-o-meter/about .

### 3.28 Samsung Health
- **Prezzo**: gratuito.
- **Funzioni 2026**: redesign (giugno 2026) su 5 pilastri; "Daily Cardio Load"; routine builder con 100+ esercizi; 90+ tipi di attività con Galaxy Watch — https://www.sammobile.com/news/major-samsung-health-update-revamped-ui-new-ai-features , https://www.samsung.com/uk/apps/samsung-health/ .
- **Forza**: set/ripetizioni/volume: dettagli non disponibili. Health Connect: non confermato nelle fonti trovate.

### 3.29 Garmin Connect
- **Prezzo**: gratuito; Connect+ 6,99 $/mese o 69 $/anno — https://dcrainmaker.com/2025/03/garmin-connect-plus-subscription-walkthrough.html .
- **Forza**: "Live Activity" (Connect+) mostra ripetizioni dal polso sul telefono e permette di correggere esercizi/ripetizioni auto-rilevati — https://the5krunner.com/2026/04/20/garmin-connect-plus-review/ .
- **Critiche**: paywall percepito su funzioni prima gratuite.

### 3.30 Fitbit → Google Health
- **Rinomina**: dal 19/05/2026 Fitbit Premium → Google Health Premium, app Fitbit → Google Health — https://androidauthority.com/google-health-premium-price-inclusions-features-3664507/ .
- **Prezzo (USA)**: 9,99 $/mese, 99,99 $/anno; Irlanda 8,99 €/mese — https://store.google.com/us/product/fitbit_premium?hl=en-US .
- **AI**: coach basato su Gemini; allenamenti "dinamici" con logging passo-passo — https://store.google.com/us/magazine/google-health-coach?hl=en-US .

---

## 4. Sintesi: gap di mercato

1. **Nessuna app trovata combina in modo nativo** (a) programma periodizzato stabile, (b) progressione automatica trasparente, (c) mappa recupero/fatica, (d) nutrizione integrata, (e) funzionamento completamente offline e (f) interfaccia pensata in italiano. Ogni concorrente copre 2–3 di questi punti.
2. **Trasparenza dell'algoritmo**: le critiche ricorrenti a Fitbod e FitnessAI (carichi "casuali", progressione bloccata) indicano domanda di suggerimenti **spiegati** ("+2,5 kg perché hai fatto 2 RIR sopra target"). MacroFactor Workouts rivendica una logica a regole: segnale che il mercato la apprezza.
3. **Nutrizione ↔ allenamento**: MacroFactor Workouts non collega le due app al lancio; MyFitnessPal/YAZIO non programmano l'allenamento. Gap chiaro.
4. **Offline e privacy**: RP Hypertrophy è web-based (nessun offline secondo recensioni); molte app AI richiedono rete per il coach. FitPilot è offline-first.
5. **Modelli di prezzo e fiducia**: le lamentele più frequenti (Fitbod, Freeletics) riguardano rinnovi e disdette. Un free tier generoso (Hevy, StrengthLog, Caliber, Gymshark, NTC) genera fiducia.
6. **Flessibilità del calendario**: lamentele su piani rigidi (Gymverse, Freeletics). Serve spostare/saltare sedute con riprogrammazione automatica.
7. **Autoregolazione intra-seduta** (JuggernautAI) e **deload automatico** (StrongLifts, RP) sono rari nelle app mass-market.
8. **Health Connect** è dichiarato solo da poche app (Gravl; Strong in beta). Su Android è un'opportunità.

## 5. Cosa deve combinare FitPilot AI

- Programmazione adattiva per **mesocicli** (stile RP/Boostcamp) + selezione esercizi consapevole del **recupero** (stile Fitbod), ma stabile e prevedibile.
- **Motore di sovraccarico progressivo a regole** spiegabile (doppia progressione, RIR opzionale, micro-incrementi, deload automatico dopo stallo o inattività).
- **Gym mode** a una mano: log del set in 1 tap con valori pre-compilati, timer di recupero automatico con notifica/schermata di blocco.
- **Check-in di recupero** pre-seduta (sonno, energia, indolenzimento) che modula volume/intensità del giorno.
- **Mappa muscolare** originale (volume settimanale e recupero per muscolo).
- **Nutrizione** con target adattivi settimanali non giudicanti, collegati agli obiettivi di allenamento.
- **Coach locale a regole** sempre disponibile offline + coach generativo opzionale (opt-in, con dati minimizzati).
- **Health Connect** in lettura/scrittura (allenamenti, peso, passi, sonno, FC).
- Free tier generoso e politica di abbonamento trasparente (promemoria prima del rinnovo).

## 6. Fonti principali (accesso 2026-12-06)
Tutte le URL sono riportate inline nelle sezioni. Elenco sintetico delle fonti ufficiali usate: help.fitbod.me, fitbod.me, macrofactor.com, help.macrofactorapp.com, hevyapp.com, help.hevyapp.com, boostcamp.app, alphaprogression.com, support.gymshark.com, myfitnesspal.com, yazio.com, store.google.com, samsung.com, schede App Store/Google Play citate tramite estratti di ricerca. Recensioni indipendenti: techradar.com, tomsguide.com, garagegymreviews.com, fortune.com, dcrainmaker.com, the5krunner.com, androidauthority.com, sammobile.com.
