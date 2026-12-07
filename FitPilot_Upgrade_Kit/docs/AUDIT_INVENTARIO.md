# Audit dell'inventario FitPilot
Data: 7 dicembre 2026. Fonte: JSON fornito dall'utente, confrontato con la presentazione già revisionata. Il repository e l'APK non sono presenti: le dichiarazioni sui test precedenti non sono state riprodotte.

## Evidenze
| Voce | Rilevazione |
|---|---:|
| Esercizi / ID univoci | 322 / 322 |
| Potenzialmente selezionabili nei piani | 299 |
| Non selezionati dai piani generati | 23 |
| Immagini dedicate / esercizi senza immagine | 0 / 322 |
| Pose schematiche condivise | 13 |
| Record con istruzioni testuali | 322 |
| WEIGHT_REPS | 195 |
| BODYWEIGHT_REPS | 92 |
| ASSISTED_REPS | 3 |
| DURATION | 21 |
| DISTANCE_DURATION | 11 |

Pacchetto `com.fitpilot.ai`, versione 1.1.0, versionCode 10100, commit dichiarato b038068. Nessun aggiornamento deve rinominare gli ID: sono referenziati nei programmi, nelle serie e nei record personali. Gli esercizi personalizzati del telefono non sono inclusi nell'inventario.

## Priorità
1. Rendere il piano comprensibile e l'avvio immediato. Tre destinazioni principali Oggi/Piano/Progressi, dettagli avanzati progressivi.
2. Distinguere le modalità di registrazione: il layout kg/ripetizioni non basta per tutti gli esercizi.
3. Persistenza e correttezza delle serie: doppio tap, annulla, ritorno dal background e aggiornamento.
4. Contenuti visivi: costruire un caricatore locale e associare media per ID, con verifica delle varianti.
5. Accessibilità: caratteri grandi, TalkBack, tastiera, schermi compatti e temi.

## Questioni emerse dal catalogo
- `jump_rope`: classificato DISTANCE_DURATION. La UI deve permettere tempo senza una distanza obbligatoria.
- Sei esercizi CARRY usano DURATION: verificare nel codice se conservano anche il carico, informazione non dimostrata dall'enum.
- Le macchine assistite hanno progressione inversa sul peso di assistenza. L'elastico non ha automaticamente un valore in kg.
- Le istruzioni di alcuni esercizi ammettono una o due attrezzature nello stesso ID: chiarire semantica e confronto storico prima di selezionare un'immagine.
- Tutti i 322 record usano la stessa generica indicazione di fonte NSCA. Non attribuire una verifica professionale individuale che non è documentata.
- Il formato del catalogo non è prova che backup, cronologia, timer o notifiche funzionino: serve ispezionare il codice e fare prove.

## Selezione media
Il confronto iniziale aveva 237 candidati. Il controllo delle descrizioni ha escluso 8 abbinamenti incompatibili: per esempio un titolo che sembrava un curl per bicipiti indicava in realtà un leg curl per femorali. È stata corretta anche la variante del bilanciere EZ. Risultato: 229 candidati, 93 irrisolti, 435 file potenziali. Il dettaglio delle esclusioni è in `rejected_matches.json`.

Il controllo visivo iniziale ha riguardato 26 immagini di 13 fondamentali. Nessun record è approvato automaticamente per produzione e nessuna tecnica è stata certificata da un professionista. Il criterio di corrispondenza deve includere attrezzo, presa, postura e numero di lati; un titolo simile o un muscolo comune non bastano.

## Cosa significa «completo» in questa consegna
Il piano di aggiornamento e il manifest coprono tutti i 322 ID. La copertura delle immagini non è completa: 93 varianti devono essere risolte e 229 abbinamenti devono essere approvati. Il fallback testuale è utilizzabile ma non è una demo visiva. Il kit non è un'app finita e non contiene un APK.
