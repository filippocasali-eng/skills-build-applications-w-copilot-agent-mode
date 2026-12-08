# FitPilot AI 1.2.0 – Registro asset e licenze

| Asset | Dove si trova nell'app | Fonte | Licenza / condizioni | Note di conformità |
|---|---|---|---|---|
| 31 icone (calendario, manubrio, grafico, utente, timer, sostituzione, storico, conferma, annulla…) | `res/drawable/ic_fp_*.xml`, generate in `ui/theme/LucideIcons.kt` e usate da `FitIcons` | Lucide Icons, dal kit (`FitPilot_Upgrade_Kit/assets/icons`, SHA-256 in `icon_manifest.json`) | ISC License | Testo in `assets/third_party/LUCIDE_LICENSE.txt`, citato in Profilo › Informazioni e licenze. Le icone FitPilot non coperte da Lucide (fiamma, cuore, coach…) sono disegnate con la stessa griglia, tratto e terminali. |
| Illustrazione introduttiva | `res/drawable-nodpi/fp_welcome_equipment.webp` (960×640, ~110 KB, dal PNG del kit da 2,4 MB) | Kit, `assets/brand/fitpilot_welcome.png` (generata per il progetto, senza media terzi in input, secondo `ASSET_NOTES.md`) | Fornita con il kit | Solo decorativa: prima schermata dell'onboarding, nascosta a TalkBack. Mai nella registrazione delle serie. |
| Immagini degli esercizi (Posizione A / Posizione B) | `assets/exercise_media/` (generata in fase di build, **non versionata**) | RepDB exercise-dataset, commit `240f80216db18050f19d9cd8402ca126476d2b96`, hash verificati dallo script del kit | Uso nell'app con credito "Exercise data by RepDB (repdb.co)" (`LICENSE-DATA.md` del dataset); niente ridistribuzione del dataset, niente derivazioni generative, niente campioni premium | Il repository è pubblico, quindi i file RepDB non vengono committati: la CI li importa e li pubblica nell'APK. Credito mostrato sotto le immagini, nel dettaglio esercizio e in Informazioni e licenze. `REPDB_LICENSE.txt` e `ATTRIBUTION.txt` sono inclusi negli asset. |
| Illustrazioni esercizi A/B, 43 esercizi (dalla 1.3.1) | aggiunte all'APK firmato da `personal/exercise_media_extra/` (**non versionata**) | Illustrazioni generate con IA tramite OpenAI su richiesta del proprietario dell'app, 8 dicembre 2026 (`CREDITI.txt` del pacchetto) | Termini di utilizzo OpenAI per lo SEE: l'utente è titolare dell'output; nessuna licenza CC o stock; esclusività e tutela autoriale non garantite | Credito «Illustrazione generata con IA per FitPilot» sotto le immagini e in Profilo › Informazioni. Nessuna foto di persone reali. Non validate biomeccanicamente da un professionista. |
| Piano delle corrispondenze esercizio → immagine | `media/exercise_media_plan.approved.json` | Piano del kit + revisione manuale | Dato del progetto | 322 esercizi: 224 approvati (`releaseApproved=true`, nota di revisione per ognuno), 10 respinti con motivo, 88 senza corrispondenza. I 98 senza immagine mostrano la descrizione testuale, senza riquadri vuoti. |
| Descrizioni degli esercizi | catalogo `assets/exercises/*.json` | Testi originali FitPilot | — | Invariati in questa versione. |
| Dati nutrizionali, Open Food Facts | invariati | vedi Informazioni e licenze | CC0 / ODbL / DbCL / CC BY-SA | Fuori dal perimetro di questa versione. |
| Font | nessun font aggiunto | — | — | Il kit non ridistribuisce font. |

## Cosa non è stato fatto, di proposito
- Nessuna immagine o video dimostrativo inventato o generato per gli esercizi.
- Nessuno scraping di app proprietarie.
- Nessun campione premium di RepDB.
- Nessun file RepDB nel repository pubblico né negli archivi del codice sorgente.

## Esercizi respinti in revisione (fallback testuale)
landmine_press (il candidato usa due mani), couch_stretch (panca invece del muro), suitcase_carry (kettlebell invece di manubrio), barbell_floor_press (bilanciere non riconoscibile), behind_the_neck_press (in piedi invece che seduto), hanging_leg_raise e toes_to_bar (vista frontale ambigua), side_plank (mano con braccio alzato invece dell'avambraccio), kettlebell_row (ginocchio sulla panca invece del passo sfalsato), cat_cow (una sola posa).

La revisione verifica movimento, variante, presa, attrezzo, lati e pose. Non è una certificazione tecnica: va confermata da un professionista prima della pubblicazione (vedi i blocchi alla pubblicazione nel report).
