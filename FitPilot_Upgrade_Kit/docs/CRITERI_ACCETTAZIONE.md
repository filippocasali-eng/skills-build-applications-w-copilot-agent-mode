# Criteri di accettazione

## Percorso essenziale
- Primo piano comprensibile senza aiuto; impostazioni principali modificabili.
- Una pressione da Oggi avvia o riprende la seduta corretta.
- Una pressione salva una serie con i valori proposti; feedback soltanto dopo persistenza riuscita.
- Recupero automatico, annulla coerente, nessuna serie registrata da sola.
- Storico accessibile, precedente non troncato, sostituzione senza trasferire carichi arbitrari.
- Adattamento del tempo preserva il completato e rende visibili i cambiamenti al restante.

## Dati e tipi
- Verifica tutti e cinque i tipi di registrazione, peso decimale italiano, kg per manubrio/totali, serie unilaterali, macchine assistite ed elastici.
- Testa doppio tap, modifica della serie precedente, completamento parziale, annulla dopo timer avviato, riapertura e sessione che attraversa la mezzanotte.
- Verifica migrazione dalla versione precedente con un database realistico e un backup esportato/ripristinato. Nessuna destructive migration.
- Il core funziona in modalità aereo dal primo avvio. Permessi negati non bloccano.
- Distinguere terminazione processo, force-stop e riavvio: documentare i limiti delle notifiche Android senza promettere timer sempre attivi.

## Contenuti e interfaccia
- Nessun media di un altro esercizio, nessun link rotto, nessuna immagine tagliata che perda informazioni importanti.
- Tutti i 322 ID restano risolti dal catalogo; immagini approvate e fallback testuali sono contati separatamente.
- Test con font al 100%, 150%, 200%, tastiera aperta, telefono compatto, temi chiaro/scuro, TalkBack, etichette e target tattili.
- La schermata della seduta non mostra contemporaneamente tutti gli strumenti avanzati.
- Il riepilogo non equipara automaticamente più volume a miglior allenamento e non inventa un record.

## Build e prove
- Build, lint e test effettivamente eseguiti con output disponibile.
- Percorso completo provato su emulatore e, se disponibile, Samsung reale. Non confondere uno schermo emulato con un dispositivo fisico.
- APK installabile, package corretto, versione aumentata, firma compatibile con l'aggiornamento; chiave mancante dichiarata.
- Screenshots reali separati dal mockup PREVIEW.pdf.
- Prova pilota con cinque utenti, da svolgere realmente: annotare riuscita autonoma, errori, esitazioni e tempi. Nessun risultato umano inventato.
- Revisione professionale dei contenuti e requisiti di distribuzione dichiarati separatamente; pubblicazione solo se autorizzata.
