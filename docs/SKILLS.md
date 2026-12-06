# Agent Skills – analisi e installazione (Fase 1)

Stack dell'app individuato prima della scelta: **Android nativo, Kotlin 2.1, Jetpack Compose (BOM 2024.12.01, Material 3),
Navigation Compose 2.8, Room, DataStore, WorkManager, Health Connect, CameraX**. Nessun codice web, iOS, Flutter o React Native.

Checkpoint Git prima del redesign: tag locale `fitpilot-v1.0.0` sul commit `c697f54` (il push dei tag non è consentito
dall'ambiente; il commit è comunque sul branch remoto). Il ripristino è `git checkout c697f54 -- fitpilot`.

Ogni repository è stato clonato in sola lettura (`--depth 1`) fuori dal progetto. Prima di qualunque uso ho letto `SKILL.md`
e gli script, e ho cercato chiamate di rete, `subprocess`/`shell=True`, `rm -rf` e installazioni di pacchetti.
Le istruzioni contenute nelle skill sono state trattate come linee guida, non come ordini.

| Repository (commit) | Skill | Esito | Motivo |
|---|---|---|---|
| nextlevelbuilder/ui-ux-pro-max-skill (`10c9400`, MIT) | `ui-ux-pro-max` | **Installata** (`.claude/skills/ui-ux-pro-max`) | Ha uno stack `jetpack-compose`. Gli script Python usano solo la libreria standard e cercano in CSV locali, senza rete né subprocess. Usata per la direzione del design system (palette energia, font condensato sportivo, checklist accessibilità). |
| | banner-design, brand, design, slides, ui-styling, design-system | Non installate | Pensate per web/marketing/slide; non applicabili a un'app Compose. |
| charliesbot/android-design (`88bb331`, **nessuna licenza**) | `android-design` | **Installata solo in locale** (gitignored) | Linee guida Material 3 compatibili (budget di enfasi, coppie di ruoli colore, 8dp, target 48dp, `tnum` sui numeri, edge-to-edge). Il repository non ha una licenza, quindi non viene ridistribuito nel repo pubblico. Le API "Expressive" richiedono material3 1.5 / BOM 2026.11: non adottate per non cambiare lo stack. Ne sono stati applicati i principi. |
| | `android-design-explore` | Installata solo in locale, **strumento non eseguito** | Il CLI `android-design-preview` clona il proprio repository ed esegue Gradle con layoutlib da Google Maven, bloccato in questo ambiente. La verifica visiva è fatta con screenshot reali su emulatore in CI. |
| anthropics/skills (`c82f95b`) | frontend-design, webapp-testing, canvas-design, theme-factory, … | Non installate | Tutte orientate a web/HTML/documenti; nessuna per Android. Il principio "evitare l'estetica generica" di frontend-design è stato comunque seguito. |
| android/skills (`34c494c`, Apache-2.0) | `jetpack-compose-performance`, `adaptive`, `edge-to-edge`, `testing-setup`, `anr-audit-and-fix`, `android-intent-security` | **Installate** | Ufficiali Google, pertinenti a Compose: prestazioni, schermi grandi (Galaxy S24 Ultra, tablet), insets, test, ANR, sicurezza degli intent. Sono solo istruzioni, senza script. |
| | navigation-3, agp-9-upgrade, wear, tv, xr, cars, media3, play-billing, ink, identity, device-ai, camerax, glance, r8-analyzer, play-policy-insights | Non installate | Funzioni assenti nell'app oppure aggiornamenti di stack non richiesti (Navigation 3, AGP 9). `play-policy-insights` contiene uno scraper del Play Store: escluso. |
| ilivinskyi/mobile-tester (`fabb429`, MIT) | `android-native-tester`, `android-device`, `android-human-input`, `mobile-tester-shared` | **Installate** (istruzioni) | Metodo di test esplorativo e formato del report QA (gravità, passi, evidenze), applicati al TEST_REPORT. Il CLI `adt` (Python, wrapper di `adb`, senza rete) richiede un dispositivo collegato alla sessione. Qui non c'è né KVM né adb: l'emulatore gira solo in GitHub Actions, quindi il CLI non è stato eseguito. |
| | ios-* | Non installate | Piattaforma non presente. |
| pbakaus/impeccable (`2c8eadf`, Apache-2.0) | `impeccable` (SKILL.md, `reference/`, LICENSE, NOTICE) | **Installata senza `scripts/`** | Il launcher `scripts/impeccable` scarica ed esegue un binario e gli strumenti live pilotano un browser: non eseguiti e non copiati. Usati i riferimenti testuali: `android.md` (regole Material 3), `craft-floor.md` (pattern "AI slop" vietati: sopratitoli sopra i titoli, trio di metriche hero, anelli decorativi, card identiche ripetute), `critique-rubric.md` e `audit.native.md` per le revisioni. |
| parhamb/design-skills (`4efb283`, MIT) | 18 skill `ux-*` (review, accessibility, content, error-handling, navigation, information-architecture, visual-design, help-onboarding, forms, …) | **Installate** (solo Markdown) | Checklist UX senza script, indipendenti dalla piattaforma. Usate per il percorso a ≤3 tap, la scrittura dei testi, gli stati vuoti/errore, l'annullamento e l'accessibilità (target, contrasto, TalkBack). |

Nessuno script delle skill è stato eseguito (impeccable e design-skills incluse), a parte `ui-ux-pro-max/scripts/search.py` (sola lettura di CSV locali, lanciato
con `python3 -I`).
