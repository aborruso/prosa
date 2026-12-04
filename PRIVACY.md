# Privacy

Prosa è un browser per Android che mostra le pagine web in modalità lettura. Non ha account, pubblicità, statistiche d'uso né server propri: chi lo sviluppa non riceve alcun dato da chi lo usa.

## Cosa resta sul telefono

- **Cronologia**: titolo, indirizzo e ora delle pagine aperte. Le voci più vecchie di 90 giorni si cancellano da sole; si possono eliminare una per una o tutte dal menu Cronologia.
- **Preferenze**: dimensione e carattere del testo, tema, siti da aprire sempre in lettura, formato e tema dell'ultima cartolina.
- **Cartoline**: quelle salvate finiscono in Immagini › Prosa; quelle condivise passano da una copia temporanea, cancellata dopo 24 ore.
- **Dati dei siti**: come ogni browser, la WebView di Android conserva cookie, cache e dati dei siti visitati.

L'estrazione dell'articolo avviene sul telefono, con [Readability](https://github.com/mozilla/readability) di Mozilla: il testo delle pagine non viene inviato a nessun servizio esterno.

## Cosa esce dal telefono

- **I siti che apri** ricevono le richieste del browser, come con qualunque altro browser, e possono usare i propri strumenti di tracciamento sulla pagina originale.
- **Le ricerche** scritte nella barra dell'indirizzo vanno a [DuckDuckGo](https://duckduckgo.com/privacy).
- **Safe Browsing di Google**: la WebView di Android lo tiene attivo e Prosa non lo disattiva. Controlla gli indirizzi contro un elenco di siti pericolosi.
- **Backup di Android**: se sul telefono è attivo il backup di Google, cronologia e preferenze di Prosa possono esservi incluse, come i dati delle altre app.
- **Condivisione**: quando condividi una pagina o una cartolina, la ricevono l'app e le persone che scegli tu.

## Permessi

Prosa chiede solo l'accesso a Internet, per caricare le pagine.

## Contatti

Per domande: aborruso+prosa@gmail.com
