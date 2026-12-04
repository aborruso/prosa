# Lettura Browser — specifica di design dell'interfaccia

Questa specifica descrive il nuovo aspetto dell'interfaccia. La logica di navigazione resta com'è (`Navigation.kt`, estrazione, gestione degli intent): cambiano solo **barra**, **pulsante lettura/originale**, **menu** e **tipografia della vista lettura**.

Riferimento visivo (canvas di design): https://claude.ai/artifact/1PXRxj6Y1AePeYYUT3j7GP
Le schermate sono quattro: lettura scura, lettura chiara, pagina originale, menu e aspetto. C'è anche una tavola tipografica.

## Istruzioni per chi implementa

- Lavora per fasi: prima la fase 1, poi la verifica, poi la fase 2. Non riscrivere `Navigation.kt`, `reader.ts` o `extract.ts`, se non dove indicato.
- La barra è **nativa**: la costruisce `MainActivity.setContentView`. La vista lettura è **HTML/CSS** in `index.html`, `src/main.ts` e `src/styles.css`. Tieni i due mondi separati come ora.
- Nessuna risorsa remota: i font vanno **inclusi nell'app**, non caricati da Google Fonts. Lo vogliono la CSP e la scelta di non avere servizi esterni.
- Esegui `npm.cmd test` e `npm.cmd run build` dopo ogni fase.

---

## Fase 1 — Barra in basso e pulsante lettura/originale (nativo, `MainActivity.kt`)

### 1.1 Posizione

In `setContentView`, inverti l'ordine nel `root`: prima `views` (peso 1), poi `bar`. La barra sta in fondo.

Il listener degli insets resta. Con la barra in basso, il padding per `ime()` la porta sopra la tastiera mentre si digita l'indirizzo, ed è il comportamento voluto.

### 1.2 Struttura della barra

```
┌──────────────────────────────────────────────────────┐  ← linea superiore 1dp (bordo)
│ [🔒 example.com/blog/lettura        ] [📖] [⋮]        │  altezza riga 48dp
└──────────────────────────────────────────────────────┘
  padding: 12dp ai lati, 10dp sopra, 10dp sotto (più l'inset di sistema)
  spazio tra gli elementi: 8dp
```

| Elemento | Componente | Misure | Note |
|---|---|---|---|
| Indirizzo | `EditText` esistente | altezza 48dp, raggio 24dp, padding orizzontale 16dp, peso 1 | sfondo `pill`; icona lucchetto 16dp a sinistra (`compoundDrawablesRelative`), padding icona 8dp; testo 16sp |
| Lettura/originale | `ImageButton` (sostituisce il `Button` con emoji) | 48×48dp, cerchio | icona vettoriale 24dp "libro aperto" (sotto) |
| Menu | `ImageButton` (sostituisce il `Button` "⋮") | 48×48dp, sfondo trasparente | icona vettoriale 24dp "tre puntini verticali" |

**Visualizzazione dell'indirizzo** (quando il campo non ha il focus): dominio in grassetto (peso 600), percorso nel colore `textMuted`. Usa uno `SpannableString` dentro `update()`, al posto di `urlBar.setText(nav.url)`. Senza schema: niente `https://`. Con il focus, l'URL completo in testo semplice, tutto selezionato.

**Stati del pulsante lettura/originale.** Lo stato visivo segue `nav.view` **e** `nav.mode`:

| Condizione | Aspetto | `contentDescription` |
|---|---|---|
| `view == READER` | sfondo pieno `accent`, icona `onAccent` | "Modalità lettura attiva. Tocca per la pagina originale" |
| `view == LOADING` | come READER, icona al 60% di opacità | "Preparazione della lettura…" |
| `view == ORIGINAL` e `mode == ORIGINAL` | sfondo trasparente, bordo 1,5dp `accent`, icona `accent` | "Pagina originale. Tocca per la modalità lettura" |
| `view == ORIGINAL` e `mode == READER` (estrazione fallita: pagina non leggibile) | sfondo trasparente, bordo 1,5dp `border`, icona `textMuted` | "Lettura non disponibile per questa pagina" |
| `nav.url == null` | disabilitato, opacità 40% | — |

Imposta anche lo stato `selected`/`activated` per i servizi di accessibilità (equivale a `aria-pressed`). Togli il commento sulle "facce" in `update()`.

**Icona "libro aperto"** (`res/drawable/ic_reader.xml`, solo tratto, tinta tramite `app:tint`/`imageTintList`):

```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp"
    android:viewportWidth="24" android:viewportHeight="24">
  <path android:strokeColor="#FF000000" android:strokeWidth="1.8"
      android:strokeLineCap="round" android:strokeLineJoin="round" android:fillColor="#00000000"
      android:pathData="M2,5h6a4,4 0,0 1,4 4v11a3,3 0,0 0,-3 -3H2z"/>
  <path android:strokeColor="#FF000000" android:strokeWidth="1.8"
      android:strokeLineCap="round" android:strokeLineJoin="round" android:fillColor="#00000000"
      android:pathData="M22,5h-6a4,4 0,0 0,-4 4v11a3,3 0,0 1,3 -3h7z"/>
</vector>
```

Lucchetto (`ic_lock.xml`): rettangolo `M7,11h10a2,2 0,0 1,2 2v6a2,2 0,0 1,-2 2H7a2,2 0,0 1,-2 -2v-6a2,2 0,0 1,2 -2z` e archetto `M8,11V7a4,4 0,0 1,8 0v4`, tratto 2. Per i tre puntini puoi usare l'icona Material "more_vert".

### 1.3 Colori (nativi)

Definiscili in `res/values/colors.xml` e `res/values-night/colors.xml` con gli **stessi nomi**. La barra segue il tema di sistema (DayNight è già configurato).

| Nome | Chiaro | Scuro | Uso |
|---|---|---|---|
| `bar` | `#FFFFFF` | `#1B1B20` | sfondo barra |
| `border` | `#E2DDD3` | `#2C2C33` | linea superiore, bordi |
| `pill` | `#F1EEE7` | `#26262C` | sfondo campo indirizzo |
| `text` | `#22201C` | `#E7E4DD` | testo |
| `textMuted` | `#6B665D` | `#A29E95` | percorso URL, icone secondarie |
| `accent` | `#1E6A61` | `#8FD0C5` | pulsante lettura attivo |
| `onAccent` | `#FFFFFF` | `#0E2B27` | icona sul pulsante attivo |

Puoi eliminare i colori `purple_*`/`teal_*` del template, se non sono usati altrove (verificalo).

### 1.4 Criteri di accettazione della fase 1

- [ ] La barra è in fondo, sopra la barra dei gesti, e sale sopra la tastiera quando si digita.
- [ ] Nessuna emoji. I tre controlli misurano 48dp e hanno una `contentDescription`.
- [ ] Il pulsante mostra correttamente i 4 stati della tabella. Il caso "lettura non disponibile" si prova con una pagina non articolo (es. una home page).
- [ ] Nell'indirizzo il dominio si legge in grassetto. Con il focus si vede l'URL completo.
- [ ] Tema chiaro e scuro seguono il sistema.

---

## Fase 2 — Tipografia della vista lettura (`src/styles.css`, `index.html`)

### 2.1 Font da includere

| Ruolo | Famiglia | Pesi/stili |
|---|---|---|
| Titoli, testo, citazioni | **Literata** (variabile: assi `wght` e `opsz`) | romano e corsivo |
| Metadati, eventuale UI nella vista | **Atkinson Hyperlegible Next** | 400, 600 |
| Codice | **Atkinson Hyperlegible Mono** | 400, 600 |
| Arabo | **Noto Naskh Arabic** | 400 (facoltativo, pesa) |

Sono tutti con licenza SIL OFL. Scarica i `.woff2` dalle fonti ufficiali (repository `googlefonts` su GitHub o Google Fonts) e mettili in `src/assets/fonts/`, insieme ai file `OFL.txt`. **Non** usare `<link>` verso `fonts.googleapis.com`. Se esiste un pacchetto npm `@fontsource` per una di queste famiglie, puoi usarlo al posto del download manuale, ma verifica nome e licenza prima di installarlo. Per CJK resta il font di sistema.

**CSP:** l'attuale `default-src 'none'` blocca anche i font locali. In `src-tauri/tauri.conf.json` aggiungi `font-src 'self'` alla stringa `csp` e non toccare il resto.

### 2.2 CSS della vista lettura

Sostituisci `src/styles.css` (mantieni le regole su `pre`/`table` scorrevoli):

```css
/* Nomi dei file indicativi: usa quelli reali dei .woff2 scaricati (le fonti ufficiali spesso distribuiscono .ttf: convertili in woff2) */
@font-face { font-family: "Literata"; src: url("./assets/fonts/Literata[opsz,wght].woff2") format("woff2"); font-weight: 200 900; font-style: normal; font-display: swap; }
@font-face { font-family: "Literata"; src: url("./assets/fonts/Literata-Italic[opsz,wght].woff2") format("woff2"); font-weight: 200 900; font-style: italic; font-display: swap; }
/* … analoghi @font-face per Atkinson Hyperlegible Next, Atkinson Hyperlegible Mono, Noto Naskh Arabic
   (nomi dei file secondo quelli scaricati) */

:root {
  color-scheme: light dark;
  --bg: #FAF8F4; --text: #22201C; --muted: #6B665D; --quote: #3D3A34;
  --code-bg: #F1EEE7; --border: #E2DDD3; --accent: #1E6A61;
  --font-text: "Literata", Georgia, serif;
  --font-ui: "Atkinson Hyperlegible Next", system-ui, sans-serif;
  --font-code: "Atkinson Hyperlegible Mono", ui-monospace, monospace;
  --size: 1.1875rem;          /* 19px */
}
@media (prefers-color-scheme: dark) {
  :root { --bg: #141417; --text: #E7E4DD; --muted: #A29E95; --quote: #CFCBC2;
          --code-bg: #1F1F24; --border: #2C2C33; --accent: #8FD0C5; }
}

html { background: var(--bg); color: var(--text); }
body { margin: 0; }

main {
  max-width: 38rem;             /* ~66 caratteri a 19px */
  margin: 0 auto;
  padding: 2.5rem 1.5rem 3rem;  /* la barra è nativa, fuori dalla WebView: niente spazio extra */
  font-family: var(--font-text);
  font-optical-sizing: auto;
  font-size: var(--size);
  line-height: 1.6;
  overflow-wrap: break-word;
  hyphens: auto;
}

main h1 { font-size: 1.5rem; line-height: 1.18; font-weight: 700; letter-spacing: -0.01em; margin: 0 0 0.75rem; }
main h2 { font-size: 1.25rem; line-height: 1.25; font-weight: 650; margin: 2rem 0 0.5rem; }
main h3 { font-size: 1.1rem; line-height: 1.3; font-weight: 650; margin: 1.6rem 0 0.4rem; }
main p, main ul, main ol { margin: 0 0 1.1rem; }
main a { color: var(--accent); text-underline-offset: 0.15em; }
main img, main figure { max-width: 100%; height: auto; }   /* oggi le immagini sono escluse da DOMPurify: regola pronta per il futuro */
main figcaption, main small { font-family: var(--font-ui); font-size: 0.85rem; color: var(--muted); }

main blockquote {
  position: relative;
  margin: 1.5rem 0;
  padding-left: 1.75rem;
  font-style: italic;
  font-size: 1.05em;
  line-height: 1.5;
  color: var(--quote);
}
main blockquote::before {
  content: "“";
  position: absolute; left: 0; top: -0.35em;
  font-size: 2.6em; line-height: 1; font-style: normal;
  color: var(--accent);
}

main code, main pre { font-family: var(--font-code); font-size: 0.8em; }
main pre {
  display: block; overflow-x: auto;
  margin: 0 0 1.1rem; padding: 1rem;
  background: var(--code-bg); border: 1px solid var(--border); border-radius: 10px;
  line-height: 1.55;
}
main :not(pre) > code { background: var(--code-bg); padding: 0.1em 0.3em; border-radius: 4px; }
main table { display: block; overflow-x: auto; border-collapse: collapse; font-family: var(--font-ui); font-size: 0.9em; }
main th, main td { border-bottom: 1px solid var(--border); padding: 0.4rem 0.75rem; text-align: left; }
main hr { border: 0; border-top: 1px solid var(--border); margin: 2rem 0; }

main [dir="rtl"], main :lang(ar) { font-family: "Noto Naskh Arabic", var(--font-text); line-height: 1.8; }

.meta { font-family: var(--font-ui); font-size: 0.875rem; color: var(--muted); margin: 0 0 1.5rem; }
```

### 2.3 Riga di metadati sotto il titolo

In `main.ts`, dentro `show()`, aggiungi dopo l'`h1` un `<p class="meta">` con `dominio · N min di lettura`. Il dominio è `new URL(article.url).hostname` senza `www.`. I minuti si calcolano da `textContent` dell'articolo: parole ÷ 200, arrotondato per eccesso, minimo 1. Usa `textContent`, mai `innerHTML`.

### 2.4 Criteri di accettazione della fase 2

- [ ] I font sono caricati senza richieste di rete: controlla in `chrome://inspect` → Network che non ci siano richieste fuori da `tauri.localhost`.
- [ ] Nessun errore CSP in console.
- [ ] Titoli, testo, citazioni (virgoletta in colore accento, niente barra laterale), codice e tabelle corrispondono alla tavola tipografica del canvas.
- [ ] Il tema chiaro/scuro della vista lettura segue il sistema, come la barra.
- [ ] I test esistenti passano.

---

## Fase 3 (facoltativa, dopo conferma) — Menu come pannello dal basso

Sostituisci il `PopupMenu` con un `BottomSheetDialog` (Material3 è già il tema base). Contenuto, dall'alto:

1. Tre azioni affiancate, ciascuna con icona e etichetta: **Condividi**, **Copia link**, **Altro browser**. Il comportamento resta quello attuale.
2. Sezione **Aspetto del testo**:
   - Dimensione: pulsanti A−/A+, passi di 1px tra 16 e 24, valore predefinito 19.
   - Carattere: Literata / Atkinson.
   - Tema: Sistema / Chiaro / Scuro.
   - "Apri sempre in lettura" per il dominio corrente.

Salva le preferenze in `SharedPreferences`. Passale alla vista lettura come secondo argomento di `lettura.show(article, prefs)`. Dal lato JS applicale con `document.documentElement.style.setProperty('--size', …)` e simili (modifica via CSSOM, non attributo `style` nell'HTML) e con una classe su `<html>` per il tema forzato. Verifica che la CSP non segnali errori.

"Apri sempre in lettura" per dominio richiede una piccola modifica a `Navigation` (modalità iniziale per dominio). Fallo solo dopo aver discusso l'impatto sui test.
