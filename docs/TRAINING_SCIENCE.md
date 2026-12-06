# FitPilot AI – Basi scientifiche del motore di allenamento e nutrizione

Versione: 2026-12-06. Destinatari: sviluppatori del motore (`fitpilot/engine`) e revisori.

Questo documento riassume le evidenze disponibili e fissa i **parametri predefiniti** che il motore deve
usare. Ogni parametro è classificato come:

- **[EVIDENZA]** – EVIDENCE-BASED: sostenuto direttamente da position stand o meta-analisi.
- **[EURISTICA]** – EVIDENCE-INFORMED HEURISTIC: coerente con le evidenze, ma il numero preciso è una
  scelta pratica (le evidenze indicano una direzione/intervallo, non un valore esatto).
- **[CONFIG]** – USER-CONFIGURABLE SETTING: preferenza dell'utente; il motore propone un default.

Regola generale: i numeri delle evidenze sono **medie di gruppo**; il motore deve adattarsi alla risposta
individuale (prestazioni registrate, RIR riportato, andamento del peso) e mai promettere risultati.

> Nota sulle fonti: le citazioni sono state verificate in questa sessione tramite ricerca web (titolo,
> rivista, anno, PMID/DOI dove indicato). L'accesso diretto a PubMed non era disponibile, quindi i
> contenuti riportati derivano dagli abstract/sintesi ufficiali e non dalla lettura integrale dei testi.
> Dove un dato non è stato verificato è scritto esplicitamente.

---

## 0. Quadro generale: position stand

- **ACSM 2009** – *Progression models in resistance training for healthy adults*: base storica del
  sovraccarico progressivo; raccomandazioni da applicare in base a obiettivi, capacità fisica e livello di
  allenamento [1].
- **ACSM 2026** – *Resistance Training Prescription for Muscle Function, Hypertrophy, and Physical
  Performance in Healthy Adults: An Overview of Reviews* (aggiorna il 2009) [2]. Sintesi di 137 revisioni
  sistematiche (>30.000 partecipanti). Punti chiave verificati:
  - ipertrofia favorita da **volumi più alti (≥10 serie/settimana per gruppo muscolare)** e dal
    sovraccarico eccentrico;
  - forza favorita da carichi pesanti (materiale divulgativo ACSM: circa **80% 1RM, 2–3 serie per
    esercizio**);
  - potenza favorita da carichi moderati (30–70% 1RM), volume basso-moderato, movimenti esplosivi;
  - allenarsi **fino al cedimento non ha modificato in modo consistente** i risultati nell'adulto sano
    medio;
  - messaggio pratico (presidente del gruppo di lavoro): allenare **tutti i principali gruppi muscolari
    almeno 2 volte a settimana** conta più del programma "perfetto"; individualizzazione e aderenza
    prima di tutto.
- **NSCA**: il manuale *Essentials of Strength Training and Conditioning* (4ª ed.) **non è stato
  verificato** in questa sessione; materiale divulgativo NSCA reperito via ricerca indica recuperi più
  lunghi (2–5 min) per carichi pesanti e multiarticolari (vedi §4).
- **ISSN**: position stand su proteine ed esercizio [12] e su diete e composizione corporea [13].

---

## 1. Volume (serie allenanti settimanali per muscolo)

**(a) Evidenze.** Relazione dose-risposta tra serie settimanali e ipertrofia (meta-regressione su 15
studi; ≥10 serie/settimana associate ai guadagni maggiori, ma con pochi dati sopra le 10 serie) [3].
ACSM 2026 conferma ≥10 serie/settimana per l'ipertrofia [2]. Meta-regressioni più recenti (Pelland et
al., *Sports Medicine* 2026) indicano relazioni dose-risposta **diverse** per ipertrofia e forza [8]; i
dettagli quantitativi (forma della curva, punto di plateau) non sono stati verificati.
"Serie allenante" = serie portata vicino al cedimento (vedi RIR, §5).

**(b) Default FitPilot** (serie allenanti/settimana per gruppo muscolare principale):

| Livello | Range | Partenza consigliata |
|---|---|---|
| Principiante | 8–12 | 8–10 |
| Intermedio | 10–16 | 12 |
| Avanzato | 12–20 | 14 |

Regole: aumentare di 1–2 serie/settimana per muscolo solo se prestazioni in crescita e recupero buono;
non superare il limite superiore senza conferma dell'utente; in deficit calorico restare nella metà
bassa del range; muscoli "di mantenimento" possono stare a ~4–6 serie.

**(c) Classificazione:** ≥10 serie per l'ipertrofia **[EVIDENZA]**; i range per livello e la progressione
del volume **[EURISTICA]**; priorità muscolari e tetto massimo **[CONFIG]**.

## 2. Frequenza

**(a) Evidenze.** Meta-analisi 2016: allenare un muscolo 2 volte/settimana > 1 volta/settimana per
l'ipertrofia (pochi studi su soggetti allenati) [4]. A volume equiparato la frequenza ha effetto scarso o
nullo sull'ipertrofia (Schoenfeld, Grgic, Krieger, *J Sports Sci*, "How many times per week should a
muscle be trained…" [5]); per la forza, nelle meta-regressioni recenti la frequenza mostra effetti più
identificabili che per l'ipertrofia [8]. ACSM 2026: almeno 2 volte/settimana [2].

**(b) Default:** **2 sessioni/settimana per gruppo muscolare**; la frequenza è soprattutto uno strumento
per distribuire il volume: se il volume per muscolo supera ~10 serie in una seduta, dividerlo su una
seduta in più. Giorni disponibili (2–6) e tipo di split decisi dall'utente.

**(c) Classificazione:** ≥2×/settimana **[EVIDENZA]**; tetto di ~10 serie per muscolo per seduta
**[EURISTICA]**; giorni/split **[CONFIG]**.

## 3. Intensità (carico) e range di ripetizioni

**(a) Evidenze.** Meta-analisi su carichi bassi (≤60% 1RM) vs alti (>60% 1RM): ipertrofia simile su un
ampio range di carichi se le serie sono portate vicino al cedimento; **forza massima maggiore con carichi
alti** [6]. ACSM 2026: forza con ~80% 1RM [2].

**(b) Default:**
- **Ipertrofia: 6–15 ripetizioni a RIR 1–3** (multiarticolari tipicamente 6–10, isolamento 10–15;
  ammesso fino a ~20–30 per isolamento se l'utente lo preferisce).
- **Forza (multiarticolari principali): 3–6 ripetizioni a RIR 1–3** (~80–90% 1RM), 2–5 serie per
  esercizio; complementari nel range ipertrofia.
- Il motore lavora per range di ripetizioni + RIR, non per % 1RM (che resta opzionale se l'utente ha un
  1RM stimato).

**(c) Classificazione:** carichi alti per la forza e ampio range efficace per l'ipertrofia
**[EVIDENZA]**; i confini 6–15 e 3–6 **[EURISTICA]**; preferenza di range **[CONFIG]**.

## 4. Recupero tra le serie

**(a) Evidenze.** Revisione sistematica sui recuperi e forza: guadagni possibili anche con recuperi
brevi (<60 s), ma nei soggetti allenati **recuperi >2 min** massimizzano la forza; nei non allenati 60–120
s sono sufficienti [7]. Uno studio su uomini allenati ha trovato maggiori guadagni di forza e ipertrofia
con recuperi più lunghi [9]. Materiale NSCA: 2–5 min per carichi pesanti/multiarticolari [vedi §0].

**(b) Default:** **multiarticolari 2–3 min** (forza pesante 3–5 min); **isolamento 60–120 s**;
principianti possono usare il limite basso. Il timer è suggerito, non imposto.

**(c) Classificazione:** recuperi più lunghi per forza nei soggetti allenati **[EVIDENZA]**; valori
esatti **[EURISTICA]**; durata effettiva **[CONFIG]** (utente con poco tempo può accorciare, accettando
qualche ripetizione in meno).

## 5. RIR (ripetizioni di riserva) e vicinanza al cedimento

**(a) Evidenze.** Meta-analisi 2023 (15 studi): l'allenamento a cedimento momentaneo **non è superiore**
al non-cedimento per l'ipertrofia; possibile relazione non lineare [10]. Meta-regressioni 2024: la forza
cresce in modo simile su un ampio range di RIR, mentre l'ipertrofia **aumenta avvicinandosi al
cedimento** [11]. ACSM 2026: il cedimento non cambia in modo consistente i risultati [2].

**(b) Default:** serie di lavoro a **RIR 1–3**; multiarticolari pesanti **RIR 2–3** (sicurezza, tecnica,
fatica); isolamento RIR 0–2 consentito (cedimento solo sull'ultima serie, opzionale). Serie con RIR ≥5
non contano come "allenanti" ai fini del volume. Principianti: partire da RIR 2–3 (stima del RIR ancora
imprecisa).

**(c) Classificazione:** non necessità del cedimento e beneficio della vicinanza al cedimento per
l'ipertrofia **[EVIDENZA]**; target 1–3 e soglia RIR ≥5 **[EURISTICA]**; uso del cedimento su isolamento
**[CONFIG]**.

## 6. RPE basato sul RIR

**(a) Evidenze.** Scala RPE specifica per l'allenamento contro resistenza basata sul RIR (RPE 10 = 0 RIR,
RPE 9 = 1 RIR, …) [14]; articolo applicativo: l'RPE è un metodo valido per stimare l'intensità e permette
di autoregolare il carico serie per serie, se implementato correttamente [15].

**(b) Default:** conversione **RPE = 10 − RIR** (range ammesso RPE 6–10, mezzi punti consentiti).
L'utente può registrare RIR o RPE; internamente si salva il RIR.

**(c) Classificazione:** scala e conversione **[EVIDENZA]**; unità mostrata (RIR o RPE) **[CONFIG]**.

## 7. Progressione

**(a) Evidenze.** Il sovraccarico progressivo è necessario per continuare ad adattarsi [1][2]. La
posizione ACSM 2009 suggerisce, per quanto noto, incrementi di carico del 2–10% quando si superano di
1–2 ripetizioni le ripetizioni previste per due sedute consecutive (formulazione **non riverificata sul
testo integrale** in questa sessione).

**(b) Default – doppia progressione con autoregolazione RIR:**
1. Per ogni esercizio: range di ripetizioni + RIR target.
2. Quando **tutte le serie** raggiungono il limite superiore del range al RIR target (o con RIR più alto)
   → aumentare il carico: **+2,5% (min. incremento disponibile) per parte superiore, +5% per parte
   inferiore**, arrotondato ai dischi/manubri disponibili.
3. Altrimenti mantenere il carico e cercare +1 ripetizione.
4. Se il RIR riportato è ≥2 sotto il target (es. cedimento inatteso) o le ripetizioni calano per 2
   sedute consecutive → ridurre il carico del 5–10% e segnalare possibile fatica (vedi §12).
5. Incrementi di volume solo dopo stallo del carico per ≥2 settimane e recupero buono (§1).

**(c) Classificazione:** principio di sovraccarico progressivo **[EVIDENZA]**; percentuali e regole
**[EURISTICA]**; incremento minimo (attrezzatura disponibile) **[CONFIG]**.

## 8. Obiettivo ipertrofia (sintesi)

Volume §1 (≥10 serie per muscolo), frequenza 2×, 6–15 ripetizioni, RIR 1–3, recuperi 2–3 min
(multiarticolari)/60–120 s (isolamento), progressione §7, surplus calorico modesto o mantenimento
(§11), proteine 1,6–2,2 g/kg. **[EVIDENZA]** per la direzione dei parametri, **[EURISTICA]** per i numeri.

## 9. Obiettivo forza (sintesi)

Multiarticolari principali 3–6 ripetizioni a RIR 1–3 (~80–90% 1RM), 2–5 serie, frequenza 2–3× per
pattern, recuperi 3–5 min, accessori in range ipertrofia. Forza dipendente dal carico [6] e dalla pratica
specifica del gesto; il volume serve meno che per l'ipertrofia [8][11]. **[EVIDENZA]** (carichi alti) +
**[EURISTICA]** (numeri).

## 10. Ricomposizione corporea

**(a) Evidenze.** La revisione di Barakat et al. (2020) documenta che la ricomposizione (aumento di massa
magra con riduzione di massa grassa) avviene anche in soggetti allenati, non solo in principianti o
persone in sovrappeso; fattori chiave: allenamento contro resistenza, proteine elevate, sonno; la
misurazione della composizione corporea ha errori rilevanti [16]. Nel deficit, perdite di peso più lente
(0,7%/settimana vs 1,4%) hanno preservato/aumentato meglio massa magra e forza in atleti [18].

**(b) Default:** calorie **da mantenimento a −10%** del TDEE stimato; proteine **~2,0 g/kg/giorno**;
volume nella parte media del range; obiettivo peso stabile o calo ≤0,25–0,5%/settimana; valutare
l'andamento su 4–8 settimane con misure di circonferenza/prestazioni, non solo sulla bilancia.

**(c) Classificazione:** fattibilità della ricomposizione **[EVIDENZA]**; calorie e proteine specifiche
**[EURISTICA]**; scelta ricomposizione vs fasi separate **[CONFIG]**.

## 11. Nutrizione

### 11.1 Energia
**(a)** Equazione di **Mifflin-St Jeor** (498 soggetti sani 19–78 anni, normopeso e obesi; più accurata
di Harris-Benedict, che sovrastimava del ~5%) [17]:

- Uomini: `REE = 10·peso(kg) + 6,25·altezza(cm) − 5·età + 5`
- Donne: `REE = 10·peso(kg) + 6,25·altezza(cm) − 5·età − 161`

Gli studi di validazione mostrano errori individuali anche del 10% o più.

**(b) Default:** TDEE = REE × fattore attività (1,2 sedentario; 1,375 leggero; 1,55 moderato; 1,725
alto; 1,9 molto alto). Dopo 2–3 settimane di registrazioni, **ricalibrare il TDEE dall'andamento reale
del peso (media mobile 7 giorni) e delle calorie registrate**.

**(c)** Equazione **[EVIDENZA]** (come stima di popolazione); fattori attività e ricalibrazione
**[EURISTICA]**; livello di attività **[CONFIG]**.

### 11.2 Proteine
**(a)** Meta-analisi di Morton et al. (49 RCT, 1863 partecipanti): oltre **1,62 g/kg/giorno** non si
osservano ulteriori guadagni di massa magra in media [19]. ISSN: **1,4–2,0 g/kg/giorno** sufficienti per
la maggior parte delle persone che si allenano [12]. In fase di dimagrimento avanzato di atleti
natural, 2,3–3,1 g/kg **di massa magra** [20].

**(b) Default:** **1,6–2,2 g/kg/giorno** (default 1,8 in mantenimento/surplus; **~2,0 in
ricomposizione**; 2,0–2,2 in deficit); distribuito in 3–5 pasti (ripartizione **[EURISTICA]**). Per
persone con obesità usare il peso obiettivo o la massa magra stimata come riferimento.

**(c)** Range **[EVIDENZA]**; valore puntuale per fase **[EURISTICA]**; preferenza entro range
**[CONFIG]**. Avviso: con patologie renali consultare il medico.

### 11.3 Grassi
**(a)** Nella preparazione di bodybuilder natural si suggerisce il 15–30% delle calorie da grassi [20];
le diete ad alto o basso contenuto di grassi/carboidrati sono simili per la composizione corporea a
parità di calorie e proteine [13]. Un minimo di grassi serve per acidi grassi essenziali e vitamine
liposolubili.

**(b) Default:** **grassi ≥0,6 g/kg/giorno** e comunque ≥20% delle calorie (si applica il maggiore dei
due); default 25–30% delle calorie.

**(c)** Esistenza di un minimo **[EVIDENZA]**; soglia 0,6 g/kg e 20% **[EURISTICA]**; percentuale
preferita **[CONFIG]**.

### 11.4 Carboidrati
**(a)** A parità di calorie e proteine, molti approcci (da low-fat a low-carb/chetogenico) sono
similmente efficaci per la composizione corporea [13]; i carboidrati sostengono le prestazioni negli
allenamenti ad alto volume (posizione congiunta AND/DC/ACSM 2016 [21]; i valori g/kg **non sono stati
verificati** in questa sessione).

**(b) Default:** carboidrati = **calorie restanti** dopo proteine e grassi; avviso se <2 g/kg/giorno con
volume alto (soglia **[EURISTICA]**, non verificata su fonte).

**(c)** **[EURISTICA]** + **[CONFIG]** (stile alimentare dell'utente).

### 11.5 Velocità di variazione del peso
**(a)** Dimagrimento: 0,5–1% del peso/settimana per massimizzare la ritenzione muscolare [20]; 0,7%
meglio di 1,4% per massa magra e forza in atleti [18]. Aumento di peso: **nessuna fonte verificata** in
questa sessione.

**(b) Default:**
- deficit: target **0,5–0,75%/settimana**, **massimo 1,0%/settimana** (il motore non propone deficit
  più aggressivi; se il calo supera l'1% per 2 settimane, aumenta le calorie);
- deficit calorico iniziale ≈ peso × %target × ~7700 kcal/kg ÷ 7 (stima **[EURISTICA]**), poi
  ricalibrazione dall'andamento reale;
- surplus per ipertrofia: **+0,25–0,5%/settimana** (principianti verso l'alto, avanzati verso il basso);
- calorie minime mai sotto il REE stimato senza supervisione.

**(c)** Range di perdita **[EVIDENZA]**; target di aumento e kcal/kg **[EURISTICA]**; ritmo scelto
**[CONFIG]** entro i limiti.

## 12. Deload

**(a) Evidenze.** Consenso Delphi tra allenatori: il deload è "un periodo di stress allenante ridotto
per mitigare la fatica fisiologica e psicologica, favorire il recupero e migliorare la prontezza per
l'allenamento successivo" [22]. In una survey su atleti di forza e physique (Sports Medicine – Open, 2024)
il deload tipico durava ~6 giorni ed era inserito circa ogni 5–6 settimane (± ~2) (titolo/autori non
verificati). RCT 2024: una settimana di **sospensione completa** a metà di un programma di 9 settimane
non ha cambiato l'ipertrofia ma ha **ridotto i guadagni di forza** rispetto all'allenamento continuo
[23]. Evidenze sperimentali su protocolli specifici di deload sono ancora scarse.

**(b) Default:**
- deload programmato ogni **4–8 settimane** (default 6; principianti possono non averne bisogno prima
  di 8) **oppure** anticipato da segnali di fatica: calo di ripetizioni/carico per 2 sedute consecutive
  sullo stesso esercizio, RIR riportato sistematicamente sotto il target, sonno/energia/dolori
  riportati in peggioramento (questionario di prontezza);
- durata 1 settimana; **volume −40–50%** (meno serie), carico invariato o −10%, RIR 3–4;
- preferire il deload con volume ridotto alla sospensione totale [23].

**(c)** Definizione e utilità del ridurre la fatica **[EVIDENZA debole/consenso]**; frequenza e
percentuali **[EURISTICA]**; attivazione manuale **[CONFIG]**.

## 13. Ritorno dopo inattività

**(a) Evidenze.** In uomini non allenati, 3 settimane di interruzione a metà di un programma non hanno
prodotto perdite significative di area muscolare e 1RM, e i guadagni alla ripresa sono stati simili a
quelli iniziali [24]. RCT 2024: forza e massa calate durante il detraining vengono recuperate
rapidamente alla ripresa [25]. Le pause reali più lunghe o in soggetti avanzati/anziani possono
comportare perdite maggiori.

**(b) Default:**
- pausa **≤14 giorni**: riprendere normalmente (eventuale prima seduta a RIR +1);
- **15–28 giorni**: prima settimana **carico −10–20%** e **volume −30–40%**, RIR 3; ritorno ai valori
  precedenti in 1–2 settimane se le prestazioni lo consentono;
- **>28 giorni**: carico −20–30%, volume −50%, 2–3 settimane di rientro; ri-stimare i massimali;
- dopo malattia/infortunio: avviso a consultare il medico; nessuna progressione automatica finché
  l'utente non conferma di stare bene.

**(c)** Recupero rapido dopo pause brevi **[EVIDENZA]** (studi su non allenati/periodi brevi); soglie e
percentuali **[EURISTICA]**; conferma di ripresa **[CONFIG]**.

---

## 14. Tabella riassuntiva per l'allineamento del motore

| Area | Default | Tipo |
|---|---|---|
| Serie/settimana per muscolo | Princ. 8–12, Interm. 10–16, Avanz. 12–20 | EURISTICA (≥10 = EVIDENZA) |
| Frequenza | 2×/muscolo/settimana; ≤~10 serie per muscolo per seduta | EVIDENZA / EURISTICA |
| Ipertrofia | 6–15 rip., RIR 1–3 | EURISTICA |
| Forza | 3–6 rip. multiarticolari, RIR 1–3, ~80–90% 1RM | EVIDENZA (carico) / EURISTICA |
| Recupero | Multiartic. 2–3 min (forza 3–5), isolamento 60–120 s | EURISTICA (direzione EVIDENZA) |
| RIR | 1–3; multiartic. 2–3; serie con RIR ≥5 non allenanti | EURISTICA |
| RPE | RPE = 10 − RIR | EVIDENZA |
| Progressione | Doppia progressione; +2,5% sup / +5% inf; −5–10% se fatica | EURISTICA |
| Ricomposizione | Mantenimento → −10%; proteine ~2,0 g/kg | EURISTICA |
| Energia | Mifflin-St Jeor × fattore attività; ricalibrazione su trend | EVIDENZA / EURISTICA |
| Proteine | 1,6–2,2 g/kg/giorno | EVIDENZA |
| Grassi | ≥0,6 g/kg e ≥20% kcal | EURISTICA |
| Carboidrati | Calorie restanti | EURISTICA / CONFIG |
| Perdita di peso | 0,5–0,75%/sett., max 1,0% | EVIDENZA (range) |
| Aumento di peso | +0,25–0,5%/sett. | EURISTICA |
| Deload | Ogni 4–8 sett. o su segnali di fatica; volume −40–50% | EURISTICA |
| Ritorno da pausa | >14 giorni: carico −10–20%, volume −30–40% (scalare con la durata) | EURISTICA |

Le differenze rispetto ai default richiesti nel brief: nessuna sostanziale. Aggiunte: tetto di volume
per seduta, soglia grassi anche in % kcal, gradazione della ripresa per durata della pausa, preferenza
per deload a volume ridotto invece della sospensione totale (in base a [23]).

## 15. Limiti e avvertenze

- FitPilot **non garantisce risultati**: le risposte individuali all'allenamento e alla dieta variano
  molto; i parametri sono medie di gruppo e stime.
- Il contenuto **non è consulenza medica, dietetica o fisioterapica** e non sostituisce un medico, un
  dietista/nutrizionista o un professionista dell'esercizio abilitato.
- Prima di iniziare consultare un medico in caso di patologie cardiovascolari, metaboliche, renali,
  gravidanza, infortuni, età avanzata con fragilità, uso di farmaci o sintomi (dolore toracico,
  vertigini, mancanza di respiro).
- Le indicazioni nutrizionali non sono adatte a minori, gravidanza/allattamento, disturbi del
  comportamento alimentare (l'app non deve proporre deficit a utenti che segnalano DCA) o patologie che
  richiedono diete specifiche.
- Le stime di calorie (equazioni, tabelle alimenti) hanno errori del 10% o più; contano le tendenze nel
  tempo.
- Interrompere l'esercizio in caso di dolore acuto; la tecnica corretta ha la priorità sul carico.
- Le evidenze si aggiornano: questo documento va rivisto almeno una volta l'anno.

---

## Bibliografia (solo voci verificate in questa sessione)

1. American College of Sports Medicine. American College of Sports Medicine position stand. Progression
   models in resistance training for healthy adults. *Med Sci Sports Exerc*. 2009;41(3):687-708.
   doi:10.1249/MSS.0b013e3181915670. PMID: 19204579.
2. Phillips SM (chair), Currier BS, D'Souza AC, Fiatarone Singh MA, et al. Resistance Training
   Prescription for Muscle Function, Hypertrophy, and Physical Performance in Healthy Adults: An
   Overview of Reviews. ACSM Position Stand. *Med Sci Sports Exerc*. 2026;58(4):851-872.
   doi:10.1249/MSS.0000000000003897. (Elenco autori completo non verificato.)
3. Schoenfeld BJ, Ogborn D, Krieger JW. Dose-response relationship between weekly resistance training
   volume and increases in muscle mass: A systematic review and meta-analysis. *J Sports Sci*.
   2017 (online 2016). doi:10.1080/02640414.2016.1210197. PMID: 27433992.
4. Schoenfeld BJ, Ogborn D, Krieger JW. Effects of Resistance Training Frequency on Measures of Muscle
   Hypertrophy: A Systematic Review and Meta-Analysis. *Sports Med*. 2016;46(11):1689-1697.
   doi:10.1007/s40279-016-0543-8. PMID: 27102172.
5. Schoenfeld BJ, Grgic J, Krieger J. How many times per week should a muscle be trained to maximize
   muscle hypertrophy? A systematic review and meta-analysis of studies examining the effects of
   resistance training frequency. *J Sports Sci*. 2019. (Titolo e autori verificati su repository
   istituzionale; PMID/DOI non verificati.)
6. Schoenfeld BJ, Grgic J, Ogborn D, Krieger JW. Strength and Hypertrophy Adaptations Between Low- vs.
   High-Load Resistance Training: A Systematic Review and Meta-analysis. *J Strength Cond Res*.
   2017;31(12):3508-3523. doi:10.1519/JSC.0000000000002200. PMID: 28834797.
7. Grgic J, Schoenfeld BJ, Skrepnik M, Davies TB, Mikulic P. Effects of Rest Interval Duration in
   Resistance Training on Measures of Muscular Strength: A Systematic Review. *Sports Med*.
   2018;48(1):137-151. PMID: 28933024.
8. Pelland JC, Remmert JF, Robinson ZP, Hinson SR, Zourdos MC. The Resistance Training Dose Response:
   Meta-Regressions Exploring the Effects of Weekly Volume and Frequency on Muscle Hypertrophy and
   Strength Gains. *Sports Med*. 2026;56(2):481-505. (Preprint SportRxiv 2024; DOI della versione
   pubblicata non verificato.)
9. Longer Interset Rest Periods Enhance Muscle Strength and Hypertrophy in Resistance-Trained Men.
   PMID: 26605807. (Titolo e PMID verificati; autori e rivista non verificati in questa sessione.)
10. Refalo MC, Helms ER, Trexler ET, Hamilton DL, Fyfe JJ. Influence of Resistance Training
    Proximity-to-Failure on Skeletal Muscle Hypertrophy: A Systematic Review with Meta-analysis.
    *Sports Med*. 2023;53(3):649-665. doi:10.1007/s40279-022-01784-y. PMID: 36334240.
11. Robinson ZP, Pelland JC, Remmert JF, Refalo MC, Jukic I, Steele J, Zourdos MC. Exploring the
    Dose-Response Relationship Between Estimated Resistance Training Proximity to Failure, Strength
    Gain, and Muscle Hypertrophy: A Series of Meta-regressions. *Sports Med*. 2024;54(9):2209-2231.
    doi:10.1007/s40279-024-02069-2.
12. Jäger R, et al. International Society of Sports Nutrition Position Stand:
    protein and exercise. *J Int Soc Sports Nutr*. 2017;14:20. doi:10.1186/s12970-017-0177-8.
    PMID: 28642676.
13. Aragon AA, et al. International society of sports nutrition position
    stand: diets and body composition. *J Int Soc Sports Nutr*. 2017;14:16.
    doi:10.1186/s12970-017-0174-y. PMID: 28630601.
14. Zourdos MC, et al. Novel Resistance Training-Specific Rating of Perceived Exertion Scale Measuring
    Repetitions in Reserve. *J Strength Cond Res*. 2016;30(1):267-275.
    doi:10.1519/JSC.0000000000001049. PMID: 26049792.
15. Helms ER, Cronin J, Storey A, Zourdos MC. Application of the Repetitions in Reserve-Based Rating of
    Perceived Exertion Scale for Resistance Training. *Strength Cond J*. 2016;38(4):42-49.
    doi:10.1519/SSC.0000000000000218.
16. Barakat C, Pearson J, Escalante G, Campbell B, De Souza EO. Body Recomposition: Can Trained
    Individuals Build Muscle and Lose Fat at the Same Time? *Strength Cond J*. 2020;42(5):7-21.
    doi:10.1519/SSC.0000000000000584. (Rivista, volume, pagine e DOI verificati; elenco autori come
    comunemente citato, non riscontrato nei risultati di ricerca.)
17. Mifflin MD, St Jeor ST, et al. A new predictive equation for
    resting energy expenditure in healthy individuals. *Am J Clin Nutr*. 1990;51(2):241-247.
    PMID: 2305711.
18. Garthe I, et al. Effect of two different weight-loss
    rates on body composition and strength and power-related performance in elite athletes.
    *Int J Sport Nutr Exerc Metab*. 2011;21(2):97-104. PMID: 21558571.
19. Morton RW, et al. A systematic review, meta-analysis and meta-regression of
    the effect of protein supplementation on resistance training-induced gains in muscle mass and
    strength in healthy adults. *Br J Sports Med*. 2018;52(6):376-384. PMID: 28698222.
20. Helms ER, Aragon AA, Fitschen PJ. Evidence-based recommendations for natural bodybuilding contest
    preparation: nutrition and supplementation. *J Int Soc Sports Nutr*. 2014;11:20.
    doi:10.1186/1550-2783-11-20. PMID: 24864135.
21. Thomas DT, Erdman KA, Burke LM. Position of the Academy of Nutrition and Dietetics, Dietitians of
    Canada, and the American College of Sports Medicine: Nutrition and Athletic Performance.
    *J Acad Nutr Diet*. 2016;116(3):501-528. doi:10.1016/j.jand.2015.12.006.
22. Bell L, Strafford BW, Coleman M, Korakakis PA, Nolan D. Integrating Deloading into Strength and
    Physique Sports Training Programmes: An International Delphi Consensus Approach. *Sports Med Open*.
    2023;9:87. doi:10.1186/s40798-023-00633-0.
23. Coleman M, Burke R, Augustin F, Piñero A, Maldonado J, Fisher JP, Israetel M, Androulakis Korakakis
    P, Swinton P, Oberlin D, Schoenfeld BJ. Gaining more from doing less? The effects of a one-week
    deload period during supervised resistance training on muscular adaptations. *PeerJ*. 2024;12:e16777.
    PMID: 38274324.
24. Effects of periodic and continued resistance training on muscle CSA and strength in previously
    untrained men. PMID: 21771261. (Titolo e PMID verificati; autori — gruppo di Ogasawara secondo la
    letteratura secondaria — e rivista non verificati.)
25. Does Taking a Break Matter–Adaptations in Muscle Strength and Size Between Continuous and Periodic
    Resistance Training. PMID: 39364857. (Titolo e PMID verificati; autori e rivista non verificati.)

Note: dove compare "et al." sono stati verificati solo il primo autore (o i primi), titolo, rivista,
anno e identificativi indicati.
