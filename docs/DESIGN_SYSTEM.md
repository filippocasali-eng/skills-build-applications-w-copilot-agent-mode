# FitPilot AI – Design system "Ember & Graphite" (1.1)

Codice: `fitpilot/app/src/main/java/com/fitpilot/ai/ui/theme/` (Theme.kt, FitIcons.kt, Haptics.kt) e `ui/components/Components.kt`.
Direzione: **strumento sportivo, non dashboard generica**. I numeri sono protagonisti (carichi, tempi, serie) in carattere
condensato. Un solo colore d'azione per schermata. Le superfici calde costruiscono la gerarchia senza ombre.

## Colore (ruoli Material, coppie X/onX ≥ 4,5:1)

| Ruolo | Uso | Chiaro | Scuro |
|---|---|---|---|
| primary (Ember) | L'unica azione che conta: Inizia, Serie completata, serie in corso | `#B4380B` | `#FF9466` |
| secondary (Teal) | Recupero, lavoro completato, progresso positivo | `#006A5E` | `#63DAC5` |
| tertiary (Gold) | Record personali e momenti da celebrare | `#775A00` | `#F2C14E` |
| surface / containers | Carta calda (chiaro), grafite calda (scuro): Lowest → Highest per la gerarchia | `#FBF8F5`… | `#131211`… |
| inverseSurface | Un solo elemento "in evidenza" (allenamento in corso, pannello completato) | | |

Regole:
- niente esadecimali nelle schermate, solo `MaterialTheme.colorScheme`;
- il colore dinamico di Android 12+ resta disponibile come opzione nelle Impostazioni.

## Tipografia

- **Barlow Condensed** (SIL OFL 1.1, `res/font`, licenza in `assets/licenses`) per display, headline e titleLarge.
- **Roboto di sistema** per testo, label e titoli piccoli.
- **Numeri**: `FitTheme.metrics.hero / large / medium / small` con cifre tabulari (`tnum`), così i valori non "saltano" quando
  cambiano.
- **Sopratitoli**: `Overline`, maiuscolo spaziato, per etichettare i numeri.

## Forme e spazi

- **Angoli**: 6 / 10 / 16 / 24 / 32dp. Card a 20dp, pannelli hero a 28dp, righe serie a 14dp.
- **Spaziature**: scala 4/8 (`Spacing.xxs…xxxl`), margine laterale 16dp.
- **Target minimo**: 48dp. In palestra `GymTouch` = 64dp per stepper e azione principale.

## Icone

`FitIcons` è un set di icone in codice con un unico stile (griglia 24, tratto 2, estremi arrotondati):
- Today, Dumbbell, Progress, Coach, Profile;
- Play, Pause, Check, Plus, Minus;
- Swap, Timer, History, Trophy, Flame, Bolt, Heart;
- More, Undo, Close, ChevronRight, Warning, Info.

Niente emoji come icone.

## Aptica (`rememberHaptics()`)

- **tick**: stepper, chip, tab.
- **confirm**: serie registrata, avvio allenamento.
- **success**: fine recupero (a schermo aperto), record nel riepilogo.
- **reject**: eliminazione di una serie.

Usa `View.performHapticFeedback`: rispetta l'impostazione di sistema e non richiede permessi.

## Componenti

- **Card e titoli**: `SectionCard` (card tonale, titolo con semantica heading, chevron se cliccabile), `SectionHeader`, `Overline`.
- **Numeri e stato**: `StatTile`, `Pill`, `Ring` (anello determinato per recupero e timer).
- **Stati**: `EmptyState`, `ErrorState` (con Riprova), `LoadingBox`, `InfoBanner` con icona.
- **Input e grafici**:
  - `Stepper` (64dp, aptico, valore toccabile per l'inserimento esatto);
  - `LineChart` (area sfumata, griglia tratteggiata, ultimo punto evidenziato, descrizione accessibile);
  - `BarList` (barre arrotondate con valore testuale).

## Layout adattivo

- **Sotto i 600dp** (telefoni, Galaxy S24 Ultra incluso, ~412dp): bottom bar.
- **Da 600dp in su** (tablet, foldable aperti, orizzontale): navigation rail, contenuto centrato con larghezza massima 760dp.
