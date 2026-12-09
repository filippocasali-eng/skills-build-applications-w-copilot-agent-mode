# Beta privata: criteri decisi prima di leggere i dati

**Decisione per la 1.6.0: beta privata, non lancio pubblico.** I motivi:
- nessuna prova con persone reali;
- nessuna prova sul telefono reale;
- nessuna revisione professionale di soglie e consigli di salute;
- target SDK e dichiarazioni Play non verificati per la pubblicazione.

## Beta (10–20 partecipanti del target, 4 settimane)
- **Distribuzione**: APK firmato inviato a mano, oppure test interno Play quando ci sarà l'account. Nessun SDK di analisi remota.
- **Dati**: raccolti a mano e in forma aggregata. Ogni partecipante, se vuole, manda a fine settimana uno screenshot di Progressi › «La tua settimana» o risponde a 3 domande.
- **Supporto**: un canale unico (email o gruppo) indicato nel messaggio d'invito.

## Metriche (definizioni fisse)
| Metrica | Definizione | Soglia per proseguire |
|---|---|---|
| Attivazione | partecipanti con la prima seduta salvata / partecipanti nuovi | ≥ 70 % |
| Ritorno a 7 giorni | partecipanti che salvano una 2ª seduta entro 7 giorni / attivati con 7 giorni completi di osservazione | ≥ 50 % |
| Perdite di dati | serie perse o duplicate segnalate | **0** |
| Usabilità | compiti del protocollo superati senza aiuto | ≥ 4/5 per compito |

Annotare a parte:
- chi si allena una volta a settimana;
- il motivo di ogni abbandono, con le parole del partecipante.

## Prezzo e valore (dopo la 2ª seduta, intervista separata dall'usabilità)
Ipotesi unica da verificare:
> «Pagheresti **una tantum 9,99 €** per la scheda che si adatta quando hai meno tempo o la macchina è occupata, tutto offline e senza account?»

Risposte possibili: sì / no / a un prezzo diverso (quale).

**Prima di implementare acquisti servono almeno 5 partecipanti attivi su 10** che rispondono sì o indicano un prezzo, e che hanno salvato almeno 4 sedute.
Cinque test di usabilità da soli non dimostrano domanda di mercato.

## Lancio pubblico: cosa serve
- Le soglie della beta raggiunte.
- La verifica di 5 minuti superata sull'S25 Ultra e su un telefono di fascia media.
- Le misure di prestazioni sul telefono reale: avvio a freddo p50 ≤ 2,5 s su 10 avvii, conferma del salvataggio p95 ≤ 250 ms su 30 serie.
- La revisione di un professionista dell'esercizio su soglie e messaggi di salute.
- Le regole Play aggiornate:
  - target SDK richiesto alla data di pubblicazione;
  - modulo sulla sicurezza dei dati;
  - dichiarazione del servizio in primo piano (timer di recupero);
  - Health Connect;
  - informativa privacy e contatto di supporto.
- La scheda dello store e le schermate devono mostrare solo funzioni verificate.
