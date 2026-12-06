# FitPilot AI – Fonti dati esterne e licenze

Ultimo aggiornamento: 2026-12-06. Documento informativo, **non è una consulenza legale**: prima della
pubblicazione su Play Store far verificare le scelte da chi ha competenza legale.

## Come è stata fatta la verifica

- **wger**: verificato direttamente sul codice sorgente ufficiale (`git clone` di
  `github.com/wger-project/wger`, branch `master`, commit `1aab357745d7`, 4 dicembre 2026): `README.md`,
  `LICENSE.txt`, `pyproject.toml`, `wger/core/fixtures/licenses.json`, `wger/utils/models.py`,
  `wger/utils/constants.py`.
- **Open Food Facts (OFF)**: le pagine ufficiali (openfoodfacts.github.io, world.openfoodfacts.org)
  **non erano raggiungibili direttamente** da questa sessione (rete limitata). Le informazioni sotto sono
  state verificate tramite ricerca web sui contenuti delle pagine ufficiali (documentazione API, FAQ di
  supporto, wiki ODbL, pagine "terms of use"). Prima della release ricontrollare le pagine linkate.
- **USDA FoodData Central**: verificato tramite ricerca web sul sito fdc.nal.usda.gov.

---

## 1. Open Food Facts

### 1.1 Endpoint prodotto (lettura)

```
GET https://world.openfoodfacts.org/api/v2/product/{barcode}.json
GET https://world.openfoodfacts.org/api/v2/product/{barcode}?fields=code,product_name,nutriments
```

- La specifica OpenAPI ufficiale elenca `GET /api/v2/product/{barcode}` con il codice a barre (es. EAN-13)
  come parametro di percorso e un parametro `fields` per limitare i campi restituiti (consigliato per
  ridurre traffico). Esiste anche l'API v3 (`/api/v3/product/{code}`); la v2 resta documentata.
- **Le operazioni di LETTURA non richiedono autenticazione**, ma richiedono uno **User-Agent
  personalizzato** che identifichi l'app (documentazione API: "READ operations … do not require
  authentication except the custom User-Agent"; FAQ supporto: usare sempre un User-Agent personalizzato).
- Formato User-Agent documentato: `app_name/app_version (URL or contact info)`.
  Proposta per FitPilot: `FitPilotAI/<versionName> (<URL del progetto o email di contatto dedicata>)`.
  Usare un contatto dedicato al progetto, non dati personali dell'utente finale.
- Ambiente di staging per test (`world.openfoodfacts.net`): **non verificato** in questa sessione,
  controllare sulla documentazione prima di usarlo.

### 1.2 Limiti di frequenza (rate limit)

- Documentazione ufficiale: **100 richieste/minuto** per le letture di prodotto (`/api/v2/product`), con
  limiti applicati per utente quando le richieste partono direttamente dal dispositivo (caso di un'app
  mobile). Il superamento restituisce **HTTP 503**.
- Limiti più bassi per ricerca e facet circolano su fonti terze (es. 10 req/min per la ricerca) ma **non
  sono stati confermati** sulle pagine ufficiali: trattarli come prudenziali.
- Per FitPilot (offline-first): chiamare l'API **solo** su scansione esplicita di un barcode, mai in
  background o per "scaricare" il database; mettere in cache locale il risultato; gestire 503/429 con
  backoff esponenziale; non usare l'API di ricerca come autocomplete per ogni tasto premuto.
  Per dataset completi usare gli export/dump ufficiali invece dell'API (indicazione generale, **non
  verificata** sulle pagine ufficiali in questa sessione).

### 1.3 Licenze

| Elemento | Licenza | Stato verifica |
|---|---|---|
| Database (insieme dei dati) | **Open Database License (ODbL) 1.0** | verificato (wiki ODbL, tutorial "License – be on the legal side", FAQ) |
| Contenuti individuali del database | **Database Contents License (DbCL) 1.0** | verificato su versioni localizzate dei Terms of use |
| Immagini dei prodotti | **Creative Commons Attribution-ShareAlike (CC BY-SA)** | verificato su versioni localizzate dei Terms of use; versione esatta da confermare sulla pagina inglese |
| Garanzie | dati forniti "così come sono", senza garanzia di accuratezza/completezza | verificato (Terms of use localizzati) |

Obblighi pratici per FitPilot (sintesi dell'ODbL, da far confermare legalmente):

1. **Attribuzione**: OFF suggerisce una dicitura come "© Open Food Facts contributors" in ogni schermata
   in cui compaiono i dati e nella pagina note legali/licenze dell'app, idealmente con link alla scheda
   prodotto su openfoodfacts.org e alla licenza ODbL.
2. **Share-alike**: se si combina il database OFF con altri dati e si **distribuisce pubblicamente** il
   database risultante (es. un dump di alimenti precaricato nell'APK che include dati OFF), quel database
   deve essere rilasciato anch'esso con ODbL. Per questo **`foods_it.json` NON contiene dati OFF**
   (solo USDA/CREA): la cache locale dei prodotti scansionati resta sul dispositivo dell'utente e non è
   ridistribuita.
3. **Immagini**: se si mostrano foto dei prodotti, rispettare CC BY-SA (attribuzione, share-alike per le
   opere derivate). Consigliato: non scaricare né incorporare immagini nella versione offline.
4. I valori nutrizionali OFF sono inseriti da volontari: mostrarli come "dati della community" e
   permettere all'utente di correggerli localmente.

Fonti consultate (tramite ricerca web):
- https://openfoodfacts.github.io/openfoodfacts-server/api/ (introduzione API, rate limit, autenticazione)
- https://openfoodfacts.github.io/documentation/docs/Product-Opener/api/ (stessa documentazione, nuovo percorso)
- https://world.openfoodfacts.org/files/redocly/api-v3.redoc-static.html (specifica OpenAPI)
- https://support.openfoodfacts.org/help/en-gb/12-api-data-reuse/94-are-there-conditions-to-use-the-api
- https://wiki.openfoodfacts.org/ODBL_License
- https://openfoodfacts.github.io/openfoodfacts-server/api/tutorials/license-be-on-the-legal-side
- https://world.openfoodfacts.org/terms-of-use (pagina inglese non letta direttamente; contenuto
  verificato su versioni localizzate, es. si.openfoodfacts.org/terms-of-use)

---

## 2. wger (Workout Manager)

Verificato sul repository ufficiale (commit `1aab357745d7`, 2026-12-04):

| Elemento | Licenza | Evidenza |
|---|---|---|
| Codice applicativo | **AGPL-3.0-or-later** | `README.md` (sezione License), `LICENSE.txt` (GNU AGPL v3), `pyproject.toml` (`license = "AGPL-3.0-or-later"`) |
| Dati esercizi/ingredienti | **Creative Commons, licenza indicata per singola voce** ("see individual entries") | `README.md` |
| Documentazione | **CC-BY-SA-4.0** | `README.md` |

Dettagli tecnici rilevanti:

- Esercizi (`Exercise`), traduzioni/descrizioni (`Translation`), immagini (`ExerciseImage`) e video
  (`ExerciseVideo`) estendono `AbstractLicenseModel`: ogni elemento ha campi `license`, `license_author`,
  `license_title`, `license_object_url`, `license_author_url`, `license_derivative_source_url`.
- Licenza **predefinita** per i nuovi contenuti: **CC-BY-SA 4.0** (`CC_BY_SA_4_LICENSE_ID = 2`).
- Licenze presenti nel fixture `licenses.json`: CC-BY-SA 3.0, CC-BY-SA 4.0, CC0 1.0, CC-BY 4.0, ODbL.
  Gli ingredienti importati da Open Food Facts sono marcati ODbL, quelli da USDA CC0.
- Le versioni storiche (es. PyPI 1.6) dichiaravano i dati iniziali di esercizi/ingredienti anche con
  CC-BY-SA 3.0: le voci più vecchie possono quindi avere CC-BY-SA 3.0.

Implicazioni per FitPilot:

1. **Non copiare codice wger** in FitPilot, a meno di voler rilasciare FitPilot sotto AGPL-3.0 (copyleft
   forte, si estende all'uso via rete).
2. **Dati degli esercizi wger**: riutilizzabili rispettando la licenza **di ciascuna voce**. Per
   CC-BY-SA è obbligatorio attribuire (autore, titolo, link, licenza) e rilasciare con CC-BY-SA le
   versioni modificate (es. descrizioni tradotte/adattate). Se si importano dati wger occorre conservare
   per ogni voce i campi licenza/autore e mostrarli nella schermata dell'esercizio o in "Licenze".
3. **Immagini/video wger**: stessa regola per elemento; alcune immagini hanno autori diversi. Per una
   app offline conviene incorporare solo immagini con licenza verificata voce per voce, o nessuna.
4. Gli esercizi attuali in `fitpilot/app/src/main/assets/exercises/` non contengono riferimenti a wger
   (controllato con grep): se in futuro si importano dati wger, aggiornare questo documento.

Fonti:
- https://github.com/wger-project/wger (README.md, LICENSE.txt, pyproject.toml, codice sorgente)
- https://pypi.org/project/wger/1.6/ (dichiarazione storica CC-BY-SA 3.0 sui dati iniziali; letta via ricerca web)

---

## 3. Banche dati nutrizionali usate per `foods_it.json`

| Fonte | Licenza / condizioni | Stato |
|---|---|---|
| USDA FoodData Central (SR Legacy) | **CC0 1.0** (pubblico dominio); USDA chiede di citare FoodData Central come fonte | verificato via ricerca su fdc.nal.usda.gov |
| CREA – Tabelle di composizione degli alimenti (2019) | condizioni d'uso **non verificate** (pagine non raggiungibili) | da verificare; possibile tutela *sui generis* delle banche dati UE |

Dettagli e voci verificate: `fitpilot/app/src/main/assets/foods/SOURCES.md`.

## 4. Testo di attribuzione proposto (schermata "Licenze e fonti")

> Dati nutrizionali di riferimento: U.S. Department of Agriculture, Agricultural Research Service,
> FoodData Central (CC0); CREA – Centro di ricerca Alimenti e Nutrizione, Tabelle di composizione degli
> alimenti. Dati dei prodotti confezionati (scansione barcode): © Open Food Facts contributors, database
> disponibile con licenza Open Database License (ODbL), contenuti con Database Contents License (DbCL),
> immagini CC BY-SA.
