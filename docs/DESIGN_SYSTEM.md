# Design system

- **Base**: Material 3, colori dinamici (Android 12+) opzionali, altrimenti palette brand; tema chiaro/scuro/sistema.
- **Colori brand**: Blu `#2F4BFF` (primario), Teal `#006A61` (secondario), Arancio `#A33E00` (terziario, accenti), Ink `#0E1220` (sfondo scuro); stati: successo `#1E8E3E`, avviso `#B26A00`, pericolo `#BA1A1A`.
- **Spaziatura**: xs 4 · s 8 · m 12 · l 16 · xl 24 · xxl 32 dp.
- **Target di tocco**: ≥ 48 dp; azioni principali in palestra (es. "SERIE COMPLETATA") ≥ 64 dp, utilizzabili con una mano.
- **Componenti condivisi** (`ui/components/Components.kt`): `AppTopBar`, `SectionCard`, `StatTile`, `InfoBanner`, `BarList`, `LoadingBox`, formattatori `fmtKg`/`fmtNum` con separatore decimale italiano.
- **Accessibilità**: `contentDescription` su icone e tab, testo scalabile (sp), nessuna informazione veicolata solo dal colore (mappa muscolare con legenda testuale e intensità a parole).
- **Lingua**: italiano, unità kg/cm/kcal.
