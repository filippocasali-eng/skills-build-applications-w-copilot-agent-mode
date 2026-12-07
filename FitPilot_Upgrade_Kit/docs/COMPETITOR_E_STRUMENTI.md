# Riferimenti e decisioni per FitPilot

Verifica documentale: 7 dicembre 2026. Si tratta di funzionalità descritte dalle fonti ufficiali, non di una prova pratica comparativa delle app. Disponibilità e differenze fra piattaforme vanno controllate prima di replicare un comportamento.

| Riferimento | Funzionalità documentata | Decisione proposta per FitPilot |
|---|---|---|
| [Hevy: routine](https://www.hevyapp.com/features/gym-routines/) e [timer](https://www.hevyapp.com/features/workout-rest-timer/) | Routine riutilizzabili, modifica durante la seduta e recupero automatico configurabile | Piano persistente, conferma della serie con un tap e recupero automatico; distinguere modifiche di oggi e del piano |
| [Strong](https://help.strongapp.io/article/228-what-is-strong) | Registrazione, storico, grafici ed esportazione dei dati | Il precedente vicino ai campi di registrazione, progressi comprensibili, export/ripristino verificato |
| [Fitbod: personalizzare la seduta](https://help.fitbod.me/hc/en-us/articles/38318585683991-Customizing-Today-s-Workout) | Adattamento di durata e attrezzatura per la giornata | Tempo disponibile prima di iniziare; variazioni locali senza distruggere il programma |
| [Freeletics: adattare la seduta con pesi](https://help.freeletics.com/hc/en-us/articles/4407875324818-Adapt-your-Weights-Training-Session) | Adattamento contestuale della seduta assegnata | «Ho meno tempo» e «Attrezzo occupato» con conseguenze visibili e possibilità di annullare |

La sintesi progettuale è nostra: tre tab, un'azione principale, dettagli progressivi e funzionamento offline. Non è una promessa di superiorità sui concorrenti e non implica copiare i loro contenuti.

## Strumenti da usare con quelli già installati

| Risorsa | Impiego | Condizione |
|---|---|---|
| [Android Skills](https://github.com/android/skills) | Compose, UI adattiva, performance e test nativi | Selezionare le skill effettivamente presenti e pertinenti |
| [Anthropic Skills](https://github.com/anthropics/skills) / frontend-design | Gerarchia visiva e direzione grafica | Applicare principi al progetto nativo, senza cambiare stack |
| [Directory ufficiale plugin Claude Code](https://github.com/anthropics/claude-plugins-official) | Verificare disponibilità di Context7, PR Review Toolkit e Kotlin LSP | Controllare nomi correnti, prerequisiti e installazioni locali; non presumere che tutto funzioni |
| [Now in Android](https://github.com/android/nowinandroid) | Riferimento tecnico Compose | Adattare solo ciò che serve, senza riscrittura dell'architettura |
| [Maestro](https://docs.maestro.dev/) | Percorsi UI su emulatore o dispositivo | Opzionale; non bloccare i test già disponibili nel progetto |
| [Lucide](https://github.com/lucide-icons/lucide) | Icone coerenti | 31 icone già incluse, anche in XML Android; nessun plugin necessario |
| [RepDB](https://github.com/RepDB/exercise-dataset) | Media degli esercizi | Commit e hash fissati; importazione locale, revisione e attribuzione |
| [Free Exercise DB](https://github.com/yuhonas/free-exercise-db) | Possibile fonte alternativa per varianti mancanti | Non incluso: verificare licenza e singole corrispondenze prima dell'uso |

Non occorre installare altri plugin indiscriminatamente. Il prompt richiede a Claude di verificare quelli già disponibili e di completare il lavoro anche se una risorsa opzionale manca. Da questa conversazione non è possibile certificare le installazioni sulla macchina dell'utente.

Nessun plugin svolge da solo tutta la produzione visiva: qui sono già forniti icone, illustrazione, token e anteprima. Claude deve integrarli e verificare i media tecnici nel contesto dell'app.
