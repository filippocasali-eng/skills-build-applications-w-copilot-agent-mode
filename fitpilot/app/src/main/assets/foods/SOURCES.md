# foods_it.json – fonti, verifiche e licenze

Data compilazione: 2026-12-06. 167 alimenti, valori **per 100 g di parte edibile**.

## Convenzioni dei campi

- `kcal`, `protein`, `fat`, `fiber`: come nella tabella di riferimento (arrotondati a 0,1 g).
- `carbs`: **carboidrati disponibili** (fibra esclusa), come nelle etichette UE. Per le voci USDA il valore
  è stato ottenuto come "Carbohydrate, by difference" **meno** "Fiber, total dietary".
- Controllo di coerenza energetica: `|kcal − (4·P + 4·C + 9·G + 2·fibra [+ 7·alcol])| ≤ max(15 kcal, 10 %)`
  superato da tutte le 167 voci (alcol considerato solo per birra e vino).
- `priceTierEur` è una stima qualitativa (BASSO/MEDIO/ALTO) del prezzo al kg nei supermercati italiani,
  **non** derivata da una fonte: è un'euristica modificabile.
- `source`:
  - `USDA FDC <fdcId>`: voce USDA FoodData Central (SR Legacy) il cui fdcId e i cui valori principali sono
    stati riscontrati online (vedi sotto).
  - `USDA SR Legacy`: valori tratti dalla conoscenza della banca dati USDA SR Legacy, **senza** fdcId
    perché l'ID non è stato verificato online (non si riportano ID non verificati).
  - `CREA 2019`: valori tratti dalla conoscenza delle Tabelle di composizione degli alimenti CREA
    (ex INRAN), usate per prodotti tipicamente italiani; **non verificati riga per riga** sulla banca dati
    ufficiale e talvolta arrotondati/approssimati.

## Metodo e limiti della verifica online

L'accesso diretto a fdc.nal.usda.gov, alimentinutrizione.it e PubMed **non era disponibile** da questa
sessione (rete limitata). La verifica è stata fatta con ricerca web, confrontando i valori con pagine che
riportano i dati USDA citando l'fdcId (es. myfooddata, getfoodfacts, foodstruct, nutritionvalue, PDF di
estratti USDA) e, per CREA/INRAN, con siti italiani che citano le tabelle INRAN. Si tratta quindi di
verifiche **su fonti secondarie** che rispecchiano la fonte primaria. Prima di una release è consigliato
un controllo diretto sulle banche dati ufficiali.

### Voci riscontrate online (30)

| id | esito |
|---|---|
| uovo_intero (FDC 171287) | 143 kcal, P 12,6, G 9,5 confermati |
| fiocchi_avena (FDC 173904) | 389 kcal, P 16,9, G 6,9, fibra 10,6 confermati |
| lenticchie_secche (FDC 172420) | 352 kcal, P 24,6, CHO 63,4 (tot.), fibra 10,7, G 1,1 confermati |
| ceci_secchi (FDC 173756) | 378 kcal, P 20,5, G 6, fibra 12,2 confermati (valori del più recente aggiornamento SR) |
| mandorle (FDC 170567) | 579 kcal, P 21,2, G 49,9 confermati |
| patate (FDC 170026) | 77 kcal, CHO 17,5 (tot.), P ~2,0, fibra 2,1 confermati |
| broccoli (FDC 170379) | 34 kcal, P 2,82, G 0,37, CHO 6,64, fibra 2,6 confermati |
| salmone_fresco (FDC 175167) | 208 kcal, P 20,4, G 13,4 confermati |
| banana (FDC 173944) | 89 kcal, P 1,1, fibra 2,6 confermati (CHO non confermato al decimale) |
| mela (FDC 171688) | 52 kcal, CHO 13,8 (tot.), fibra 2,4, P 0,3 confermati |
| noci (FDC 170187) | 654 kcal, P 15,23, G 65,21, CHO 13,71 confermati |
| merluzzo (FDC 171955) | 82 kcal, P 17,81, G 0,67 confermati |
| parmigiano (FDC 170848, "Cheese, parmesan, hard") | 392 kcal, P 35,75, G 25,83, CHO 3,22 confermati |
| olio_evo (FDC 171413) | ID confermato; fonti secondarie 881–884 kcal, G ~100 |
| carote (FDC 170393) | 41 kcal, P 0,9, CHO 9,6 (tot.), fibra 2,8 confermati |
| spinaci (FDC 168462) | 23 kcal, P 2,9, CHO 3,6 (tot.), fibra 2,2 confermati |
| arancia (FDC 169097) | 47 kcal (pagina FDC), CHO ~11,8 (tot.), fibra 2,4 confermati |
| piselli_surgelati (FDC 170016) | 77 kcal, P 5,22, CHO 13,62 (tot.) confermati; fibra 4,5 da una sola fonte |
| pomodori (FDC 170457) | solo 18 kcal confermato (pagina FDC); P e CHO non confermati |
| yogurt_greco_0 (FDC 170894) | 59–60 kcal, P ~10, CHO 3,6 confermati |
| riso_bianco_crudo | ~365 kcal, P ~7, CHO ~80 (tot.) confermati; fdcId non confermato |
| pasta_semola_cruda ("Pasta, dry, unenriched") | 371 kcal confermato; P/CHO coerenti (calcolati da porzione) |
| tonno_naturale_sgocciolato | ~116 kcal, P ~25,5, G ~0,8 (calcolati da porzione da 1 oz) |
| latte_intero | ~60–61 kcal, P 3,2–3,3, G 3,2, CHO 4,6–4,8 confermati; fdcId ambiguo, non riportato |
| macinato_bovino_15 | 215 kcal confermato; P/G coerenti (calcolati da porzione) |
| cioccolato_fondente | 598 kcal, G 42,63, fibra 10,9 confermati (NDB 19904; fdcId non confermato) |
| petto_pollo_crudo | solo parzialmente: fonti secondarie 110–120 kcal, P ~23, G 1,2–2,6 |
| bresaola (CREA) | 151 kcal, P 32, G 2,6 confermati su siti che citano tabelle INRAN |
| mozzarella_vaccina (CREA) | 253 kcal e ripartizione energetica confermati su sito che cita INRAN |
| pane_comune (CREA) | 289 kcal e carboidrati disponibili 66,9 g confermati su siti che citano INRAN; proteine non confermate |

Nota: per la ricotta sono stati trovati online i valori USDA (174 kcal, P 11,3, G 13,0), ma nel file è
stato mantenuto il valore CREA (ricotta vaccina italiana, ~146 kcal), più rappresentativo del prodotto
italiano e **non verificato** online.

### Voci non verificate online (137)

Tutte le altre voci (sorgente `USDA SR Legacy` o `CREA 2019`) derivano dalla conoscenza delle tabelle di
riferimento, sono state controllate solo per coerenza energetica e plausibilità, e possono differire di
alcuni punti percentuali dai valori ufficiali correnti. Le voci `CREA 2019` più approssimate (valori
ricostruiti/arrotondati) sono: pasta_integrale_cruda, farro_crudo, pane_integrale, fette_biscottate,
crackers, grissini, farina_00, ceci_scatola, fagioli_scatola, lenticchie_scatola, pomodori_pelati,
passata_pomodoro, biscotti_secchi, biscotti_frollini, orata, pecorino_romano.

## Licenze e condizioni d'uso delle fonti

- **USDA FoodData Central**: i dati FDC non sono coperti da copyright e sono pubblicati con licenza
  **CC0 1.0 Universal**; USDA chiede di citare FoodData Central come fonte (fdc.nal.usda.gov, verificato
  via ricerca). Citazione suggerita: "U.S. Department of Agriculture, Agricultural Research Service.
  FoodData Central" (con anno/versione).
- **CREA – Tabelle di composizione degli alimenti**: **non è stato possibile verificare online** le
  condizioni d'uso/licenza della banca dati (pagine non raggiungibili da questa sessione). Le singole
  informazioni nutrizionali (fatti) non sono di per sé tutelate, ma nell'UE una banca dati può essere
  protetta dal diritto *sui generis* (Direttiva 96/9/CE) se se ne estrae una parte sostanziale.
  **Azione consigliata**: verificare i termini su alimentinutrizione.it / CREA o chiedere autorizzazione;
  in alternativa sostituire le 38 voci `CREA 2019` con equivalenti USDA (CC0). Questo file ne riprende
  un numero limitato e rielaborato (arrotondato, carboidrati normalizzati), con citazione della fonte.
- **Prezzi (`priceTierEur`)**: stima interna, nessuna fonte.
