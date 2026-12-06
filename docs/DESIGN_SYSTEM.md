# FitPilot AI – Design system "Ember & Graphite" (1.1)

Codice: `fitpilot/app/src/main/java/com/fitpilot/ai/ui/theme/` (Theme.kt, FitIcons.kt, Haptics.kt) e `ui/components/Components.kt`.
Direzione: **strumento sportivo, non dashboard generica**. I numeri sono protagonisti (carichi, tempi, serie) in carattere
condensato. Un solo colore d'azione per schermata. Le superfici calde costruiscono la gerarchia senza ombre.

## Colore (ruoli Material, coppie X/onX ≥ 4,5:1, misurate)

| Ruolo | Uso | Chiaro | Scuro |
|---|---|---|---|
| primary (Ember) | L'unica azione che conta: Inizia, Serie completata, serie in corso | `#B4380B` | `#FF9466` |
| secondary (Teal) | Recupero, lavoro completato, progresso positivo | `#006A5E` | `#63DAC5` |
| tertiary (Gold) | Record personali e momenti da celebrare | `#775A00` | `#F2C14E` |
| surface / containers | Carta calda (chiaro), grafite calda (scuro): Lowest → Highest per la gerarchia | `#FBF8F5`… | `#131211`… |
| inverseSurface | Un solo elemento "in evidenza" (allenamento in corso, pannello completato) | | |

Contrasto misurato con `fitpilot/tools/design/contrast_check.py` (WCAG 2.x) su 20 coppie per tema: minimo **5,33:1**
(chiaro, primary su surfaceContainerLow); tutte le coppie superano 4,5:1 in chiaro e in scuro.

Tema chiaro o scuro: si sceglie dal contesto d'uso, non dalla categoria "app sportiva". In palestra la luce varia
(sale luminose, zone pesi più scure): il predefinito resta **quello di sistema**, ed entrambi i temi sono curati allo stesso
livello e verificati con screenshot.

Regole:
- niente esadecimali nelle schermate, solo `MaterialTheme.colorScheme`;
- il colore dinamico di Android 12+ resta disponibile come opzione nelle Impostazioni.

## Tipografia

- **Barlow Condensed** (SIL OFL 1.1, `res/font`, licenza in `assets/licenses`) per display, headline e titleLarge.
- **Roboto di sistema** per testo, label e titoli piccoli.
- **Numeri**: `FitTheme.metrics.hero / large / medium / small` con cifre tabulari (`tnum`), così i valori non "saltano" quando
  cambiano.
- **Etichette in maiuscolo** (`Overline`): solo per intestazioni di colonna nelle tabelle (es. Serie / Precedente / Oggi).
  Mai sopra un titolo: il titolo parla da solo, le informazioni di contorno vanno in una riga di testo sotto.

## Forme e spazi

- **Angoli**: 6 / 10 / 16 / 24 / 32dp. Card a 20dp, pannelli hero a 28dp, righe serie a 14dp.
- **Spaziature**: scala 4/8 (`Spacing.xxs…xxxl`), margine laterale 16dp.
- **Target minimo**: 48dp. In palestra `GymTouch` = 64dp per stepper e azione principale.

## Icone

`FitIcons` è l'unico set di icone dell'app: disegnate in codice con un solo stile (griglia 24, tratto 2, estremi
arrotondati). Valutati Material Symbols, Lucide e Phosphor: tutti e tre richiederebbero un'aggiunta di dipendenze o asset
(la release non è minificata, quindi `material-icons-extended` peserebbe diversi MB). Il set proprio segue la stessa
grammatica di Lucide (contorno 2px, angoli arrotondati) senza importarne i file. Dalla 1.1 nessuna icona Material "filled"
è più usata: lo stile non è misto.

| Ambito | Icone |
|---|---|
| Navigazione | Today, Dumbbell, Progress, Coach, Profile, Back, ChevronLeft/Right/Up/Down, More, Close |
| Allenamento | Play, Pause, Check, CheckCircle, Plus, Minus, Swap, Timer, Undo, History, Bolt |
| Corpo e progressi | Muscle, Scale, Trophy, Flame, Heart/HeartFilled, Camera, Calendar |
| Strumenti | Search, Edit, Trash, Share, Send, Download, Book, Calculator, Settings, Lock, Warning, Info |

Niente emoji né caratteri Unicode al posto delle icone (verificato con una scansione del sorgente).

## Icona dell'app, splash e widget

- **Icona adattiva**: fondo Ember pieno (nessun gradiente), manubrio bianco inclinato di 35° (allenamento che sale),
  dentro la zona sicura di 66dp; il livello monocromatico usa lo stesso disegno (icone a tema di Android 13+).
- **Splash** (`core-splashscreen`): fondo grafite caldo `#131211`, icona su cerchio Ember.
- **Widget**: superficie grafite piena, testo bianco (contrasto > 15:1). Sostituiscono il gradiente blu/teal della 1.0.

## Illustrazioni

Le immagini dell'app hanno una funzione, non sono riempitivi:
- **Anatomia**: la figura muscolare vettoriale (fronte/retro) compare nel dettaglio esercizio, nella mappa muscolare e,
  dalla 1.1, nel riepilogo di fine allenamento ("Muscoli allenati", intensità proporzionale alle serie).
- **Esercizi**: pittogrammi vettoriali per schema motorio (`ExercisePictogram`).
- Nessuna foto o illustrazione scaricata: tutto è vettoriale, offline e originale.

## Aptica (`rememberHaptics()`)

- **tick**: stepper, chip, tab.
- **confirm**: serie registrata, avvio allenamento.
- **success**: fine recupero (a schermo aperto), record nel riepilogo.
- **reject**: eliminazione di una serie.

Usa `View.performHapticFeedback`: rispetta l'impostazione di sistema e non richiede permessi.

## Componenti

- **Card e titoli**: `SectionCard` (card tonale, titolo con semantica heading, chevron se cliccabile), `SectionHeader`.
  Le card servono a raggruppare contenuti diversi; le liste di collegamenti sono righe in un unico gruppo (Profilo,
  Progressi › Approfondimenti), le sezioni leggere (settimana, recupero, scorciatoie di Oggi) stanno sul fondo senza card.
- **Numeri e stato**: `StatTile`, `Pill`, `Ring` (solo per il timer di recupero, dove l'anello è il tempo che scorre;
  il punteggio di recupero è un numero con etichetta).
- **Feedback**: snackbar con "Annulla" dopo ogni serie registrata (1 tap per correggere), aptica, banner per pausa e dolore.
- **Stati**: `EmptyState`, `ErrorState` (con Riprova), `LoadingBox`, `InfoBanner` con icona.
- **Input e grafici**:
  - `Stepper` (64dp, aptico, valore toccabile per l'inserimento esatto);
  - `LineChart` (area sfumata, griglia tratteggiata, ultimo punto evidenziato, descrizione accessibile);
  - `BarList` (barre arrotondate con valore testuale).

## Layout adattivo

- **Sotto i 600dp** (telefoni, Galaxy S24 Ultra incluso, ~412dp): bottom bar.
- **Da 600dp in su** (tablet, foldable aperti, orizzontale): navigation rail, contenuto centrato con larghezza massima 760dp.
