# Prosa — specifica di design dell'interfaccia

Questa specifica descrive il nuovo aspetto dell'interfaccia. La logica di navigazione resta com'è (`Navigation.kt`, estrazione, gestione degli intent): cambiano solo **barra**, **pulsante lettura/originale**, **menu** e **tipografia della vista lettura**.

Riferimento visivo (canvas di design): https://claude.ai/artifact/1PXRxj6Y1AePeYYUT3j7GP
Le schermate sono cinque: lettura scura, lettura chiara, pagina originale, menu e aspetto, torna all'inizio, cronologia. C'è anche una tavola tipografica, e una riga dedicata alla cartolina (fase 4).

## Nome dell'app: Prosa

L'app si chiama **Prosa**, al posto di "Lettura Browser". Cambia solo ciò che vede l'utente:

| File | Cosa cambiare |
|---|---|
| `src-tauri/tauri.conf.json` | `productName` e `app.windows[0].title` → `"Prosa"` |
| `src-tauri/gen/android/app/src/main/res/values/strings.xml` | `app_name` e `main_activity_title` → `Prosa` (è il nome sotto l'icona) |
| `index.html` | `<title>` e il testo segnaposto `<h1>` → `Prosa` |
| `README.md` | titolo e prima riga |

**Non cambiare** l'`identifier` (`it.letturabrowser.app`), il package Kotlin, il nome del tema `Theme.lettura_browser`, il nome della cartella o della libreria Rust. Cambiarli renderebbe l'app un'altra app per Android: non si aggiornerebbe sopra quella installata e perderebbe l'impostazione di browser predefinito. Se un giorno servirà, si farà come passo a sé.

Fai il cambio quando non ci sono build in corso, poi riesegui test e build. Verifica che sotto l'icona compaia "Prosa".

## Istruzioni per chi implementa

- Lavora per fasi, in quest'ordine: **1 → 1b → 2 → 3, 5 e 6 insieme → 7 → 4**. Dopo ogni passo verifica sul telefono. Non riscrivere `Navigation.kt`, `reader.ts` o `extract.ts`, se non dove indicato.
- La barra è **nativa**: la costruisce `MainActivity.setContentView`. La vista lettura è **HTML/CSS** in `index.html`, `src/main.ts` e `src/styles.css`. Tieni i due mondi separati come ora.
- Nessuna risorsa remota: i font vanno **inclusi nell'app** tramite npm, come indicato in 2.1, e non caricati da Google Fonts. Lo vogliono la CSP e la scelta di non avere servizi esterni.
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

## Fase 1b — Pulsante "torna all'inizio" e linea di avanzamento (nativo)

Riferimento: schermata "Torna all'inizio" nel canvas.

### Dove

È un `ImageButton` **nativo**, sovrapposto a entrambe le viste: aggiungilo come terzo figlio del `FrameLayout` `views` in `setContentView`, dopo `site`, con gravità `bottom|end` e margini di 16dp. Così funziona sia in lettura sia sulla pagina originale, senza toccare HTML, `main.ts` o CSP.

### Aspetto

- 48×48dp, cerchio. Sfondo `pill`, bordo 1dp `border`, icona `text`, elevazione 4dp.
- Icona vettoriale 24dp "freccia su", solo tratto, spessore 2: `M12,19V5` e `M6,11l6,-6 6,6`.
- `contentDescription`: "Torna all'inizio".
- Non usa il colore `accent`: non deve competere con il pulsante lettura.

### Quando compare

Ascolta lo scorrimento della vista visibile con `View.setOnScrollChangeListener` (disponibile da API 23; minSdk è 29). Registralo su `site` e su `reader` (in `onWebViewCreate`); conta solo la vista visibile in quel momento.

| Condizione | Azione |
|---|---|
| `scrollY > 1,5 × altezza della vista` **e** risalita cumulativa ≥ 24dp | mostra |
| discesa cumulativa ≥ 24dp | nascondi |
| `scrollY < 0,5 × altezza della vista` | nascondi |
| cambio di pagina, cambio di modalità, `nav.view == LOADING` | nascondi e azzera i contatori |

Il contatore cumulativo si azzera quando cambia la direzione. Così piccoli tremolii del dito non fanno lampeggiare il pulsante.

Per comparsa e scomparsa usa dissolvenza più spostamento di 8dp, in 150ms. Se `ValueAnimator.areAnimatorsEnabled()` è `false` (animazioni disattivate nel sistema), cambia solo la visibilità, senza animazione.

### Al tocco

Scorri la vista visibile all'inizio. Con le animazioni attive usa `ObjectAnimator.ofInt(vista, "scrollY", 0)` con durata 300ms; altrimenti usa `vista.scrollTo(0, 0)`. Poi nascondi il pulsante e sposta il focus di accessibilità sul primo contenuto (`sendAccessibilityEvent(TYPE_VIEW_FOCUSED)` sulla vista) o, in alternativa, sul campo indirizzo. Verifica sul telefono che l'animazione dello `scrollY` risulti fluida con la WebView. Se non lo è, usa `scrollTo` diretto.

### Linea di avanzamento (stessa fase)

È una `View` alta 2dp, colore `accent`, posizionata sul bordo superiore della barra, larga quanto la percentuale letta:

```
avanzamento = scrollY / max(1, contentHeight × densità − altezzaVista)
```

`contentHeight` di `WebView` è in pixel CSS. La formula vale a zoom 1, il caso della vista lettura. Sulla pagina originale l'utente può zoomare: lì il valore è indicativo, e la linea si può anche mostrare solo in lettura. Aggiornala nello stesso listener di scorrimento. Toccare la linea (area di tocco minima 48dp in altezza, che sporge sopra la barra in modo trasparente) ha lo stesso effetto del pulsante.

### Criteri di accettazione della fase 1b

- [ ] In un articolo lungo, scendendo il pulsante non compare. Risalendo anche di poco, oltre una schermata e mezza, compare in basso a destra sopra la barra.
- [ ] Il tocco riporta all'inizio, sia in lettura sia sulla pagina originale.
- [ ] Il pulsante non compare durante il caricamento e sparisce al cambio di pagina o di modalità.
- [ ] Con "Rimuovi animazioni" attivo in Android, comparsa e scorrimento sono istantanei.
- [ ] TalkBack legge "Torna all'inizio".
- [ ] La linea di avanzamento cresce con la lettura e arriva in fondo a fine articolo.

## Fase 2 — Tipografia della vista lettura (`src/styles.css`, `index.html`)

### 2.1 Font: come includerli (passi esatti)

I font arrivano da npm tramite i pacchetti **Fontsource**, che contengono i `.woff2` e i relativi `@font-face`. Vite li copia in `dist/assets/` e la vista lettura li carica dalla propria origine, senza nessuna richiesta di rete. Tutti i pacchetti hanno licenza OFL-1.1, verificata con `npm view` il 4 dicembre 2026 (versione 5.3.0).

| Ruolo | Pacchetto | Foglio da importare | `font-family` risultante |
|---|---|---|---|
| Titoli, testo, citazioni | `@fontsource-variable/literata` | `opsz.css` + `opsz-italic.css` (assi peso **e** dimensione ottica) | `'Literata Variable'` |
| Metadati, UI nella vista | `@fontsource-variable/atkinson-hyperlegible-next` | `wght.css` | `'Atkinson Hyperlegible Next Variable'` |
| Codice | `@fontsource-variable/atkinson-hyperlegible-mono` | `wght.css` | `'Atkinson Hyperlegible Mono Variable'` |
| Arabo | `@fontsource-variable/noto-naskh-arabic` | `wght.css` | `'Noto Naskh Arabic Variable'` |

Per CJK resta il font di sistema.

**Passo 1 — installa**

```powershell
npm.cmd install @fontsource-variable/literata @fontsource-variable/atkinson-hyperlegible-next @fontsource-variable/atkinson-hyperlegible-mono @fontsource-variable/noto-naskh-arabic
```

**Passo 2 — importa in `src/main.ts`**, in cima e prima di `./styles.css`:

```ts
import '@fontsource-variable/literata/opsz.css';
import '@fontsource-variable/literata/opsz-italic.css';
import '@fontsource-variable/atkinson-hyperlegible-next/wght.css';
import '@fontsource-variable/atkinson-hyperlegible-mono/wght.css';
import '@fontsource-variable/noto-naskh-arabic/wght.css';
import './styles.css';
```

I file sono divisi per alfabeto (`unicode-range`): il WebView scarica dal bundle solo i sottoinsiemi che la pagina usa davvero.

**Passo 3 — CSP.** L'attuale `default-src 'none'` blocca anche i font locali. In `src-tauri/tauri.conf.json` aggiungi `font-src 'self'` alla stringa `csp` e non toccare il resto.

**Passo 4 — niente font in linea.** Vite trasforma in `data:` URI i file più piccoli di `build.assetsInlineLimit` (4 KB di default), e la CSP li bloccherebbe. Dopo `npm.cmd run build` controlla `dist/assets/`: deve contenere i `.woff2`, e in `dist/assets/*.css` non deve esserci `data:font`. Se ce n'è, in `vite.config.ts` imposta `build.assetsInlineLimit: 0`. Non aggiungere `data:` alla CSP.

**Passo 5 — licenze.** I pacchetti includono già il file `LICENSE` (OFL). Aggiungi al README una riga "Font: Literata, Atkinson Hyperlegible Next/Mono, Noto Naskh Arabic — SIL Open Font License 1.1, via Fontsource".

**Verifica:** in `chrome://inspect`, Network, i font devono arrivare da `tauri.localhost` e nessuna richiesta deve uscire verso altri host. In Elements, il pannello Computed → Rendered Fonts di un paragrafo deve indicare "Literata Variable".

### 2.2 CSS della vista lettura

Sostituisci `src/styles.css` (mantieni le regole su `pre`/`table` scorrevoli):

```css
:root {
  color-scheme: light dark;
  --bg: #FAF8F4; --text: #22201C; --muted: #6B665D; --quote: #3D3A34;
  --code-bg: #F1EEE7; --border: #E2DDD3; --accent: #1E6A61;
  --font-text: "Literata Variable", Georgia, serif;
  --font-ui: "Atkinson Hyperlegible Next Variable", system-ui, sans-serif;
  --font-code: "Atkinson Hyperlegible Mono Variable", ui-monospace, monospace;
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

main [dir="rtl"], main :lang(ar) { font-family: "Noto Naskh Arabic Variable", var(--font-text); line-height: 1.8; }

.meta { font-family: var(--font-ui); font-size: 0.875rem; color: var(--muted); margin: 0 0 1.5rem; }
```

### 2.3 Riga di metadati sotto il titolo

In `main.ts`, dentro `show()`, aggiungi dopo l'`h1` un `<p class="meta">` con `dominio · N min di lettura`. Il dominio è `new URL(article.url).hostname` senza `www.`. I minuti si calcolano da `textContent` dell'articolo: parole ÷ 200, arrotondato per eccesso, minimo 1. Usa `textContent`, mai `innerHTML`.

### 2.4 Link verso altri siti

Riferimento: primo paragrafo delle schermate "Lettura · scuro" e "Lettura · chiaro" nel canvas. "la nostra guida" è un link interno, "Readability di Mozilla ↗" un link esterno.

**Regola.** Nella vista lettura, un link che porta a un **dominio registrato diverso** da quello dell'articolo riceve una piccola freccia ↗ dopo il testo. I link interni allo stesso sito restano normali.

**Come si confronta il dominio.** Usa la Public Suffix List tramite la libreria **`tldts`** (licenza MIT; versione 7.6.4 verificata il 4 dicembre 2026), con `getDomain(url, { allowPrivateDomains: true })`. L'opzione serve per i domini "privati" della lista: senza, `foo.github.io` e `bar.github.io` risulterebbero lo stesso sito. Risultati verificati:

| URL | `getDomain` (con l'opzione) |
|---|---|
| `https://www.lemonde.fr/…` e `https://abonnes.lemonde.fr/…` | `lemonde.fr` (stesso sito: nessuna freccia) |
| `https://www.bbc.co.uk/…` e `https://news.bbc.co.uk/…` | `bbc.co.uk` (stesso sito) |
| `https://foo.github.io/` e `https://bar.github.io/` | domini diversi (freccia) |
| indirizzi IP, `localhost` | `null`: confronta allora l'`hostname` esatto |

**Dove.** In `reader.ts`, dentro `renderArticle`, nel ciclo che già risolve i link, dopo `webUrl()`: se il link ha un `href` valido e il suo dominio è diverso da quello di `pageUrl`, aggiungi la freccia. Non marcare i link senza `href` (rimossi dalla pulizia) né quelli solo con un'ancora (`#…`) nella stessa pagina.

**Come si disegna** (senza toccare la CSP):
- crea con `document.createElementNS` un piccolo `<svg>` (viewBox 24, due tracciati `M7 17L17 7` e `M8 7h9v9`, tratto 2,4, estremi arrotondati), con `aria-hidden="true"` e classe `ext`;
- avvolgi l'ultima parola del link e l'icona in uno `<span class="nowrap">`, così la freccia non va mai da sola a capo;
- aggiungi dentro il link uno `<span class="sr-only"> (altro sito)</span>` per i lettori di schermo.

Non usare immagini esterne, `data:` URI, `innerHTML` o attributi `style`: solo elementi creati via DOM e classi.

```css
main a .ext { width: 0.7em; height: 0.7em; margin-left: 0.18em; vertical-align: 0.05em;
              stroke: var(--muted); fill: none; stroke-width: 2.4; stroke-linecap: round; stroke-linejoin: round; }
main .nowrap { white-space: nowrap; }
.sr-only { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
```

Aggiungi test in `test/browser.test.mjs`: stesso dominio con sottodomini diversi (nessuna freccia), dominio diverso (freccia), `github.io` con nomi diversi (freccia), IP (confronto dell'hostname), ancore interne (nessuna freccia).

### 2.5 Criteri di accettazione della fase 2

- [ ] I font sono caricati senza richieste di rete (vedi la verifica in 2.1) e `dist/assets/` contiene i `.woff2`.
- [ ] Nessun errore CSP in console.
- [ ] Titoli, testo, citazioni (virgoletta in colore accento, niente barra laterale), codice e tabelle corrispondono alla tavola tipografica del canvas.
- [ ] Il tema chiaro/scuro della vista lettura segue il sistema, come la barra.
- [ ] I link verso altri siti hanno la freccia ↗; quelli interni, anche su sottodomini dello stesso sito, no. TalkBack legge "(altro sito)".
- [ ] I test esistenti passano.

---

## Fase 3 — Menu come pannello dal basso (da fare insieme alle fasi 5 e 6)

Riferimento: nel canvas, schermate "Tocco su ⋮ · menu di base" e "Menu › Aspetto del testo" (sono collegate: prova con Play da "Lettura · scuro").

Sostituisci il `PopupMenu` con un `BottomSheetDialog` (Material3 è già il tema base). Sono **due livelli**.

**Livello 1 — menu di base** (si apre toccando ⋮). Dall'alto:
1. **Intestazione della pagina:** cerchio da 40dp con l'iniziale del dominio, titolo della pagina (16sp, peso 600, una riga con "…") e dominio (14sp, `textMuted`). Separatore 1dp sotto. Senza pagina aperta l'intestazione non c'è.
2. **Azioni**, una per riga, ogni riga alta 56dp, icona 24dp `textMuted` a sinistra ed etichetta 16sp:
   - **Cronologia** (apre la fase 5; attiva anche senza pagina aperta);
   - **Condividi**;
   - **Copia link**;
   - **Apri in altro browser**.

   Le ultime tre mantengono il comportamento attuale e sono disattivate se `nav.url == null`.
3. Separatore, poi la riga **Aspetto del testo** con la freccia a destra: apre il livello 2.
4. Ultima riga, sempre presente: **Informazioni su Prosa** (icona "i" in un cerchio). Apre la schermata Informazioni della fase 6. È attiva anche senza pagina aperta.

Padding orizzontale 20dp, angoli superiori arrotondati 20dp, maniglia di trascinamento 36×4dp. Il pannello si chiude toccando l'area scurita sopra o con il gesto indietro.

**Livello 2 — Aspetto del testo.** Sostituisce il contenuto del pannello, senza aprire un secondo pannello sopra il primo. In alto c'è una freccia indietro (48dp) che torna al livello 1 e il titolo "Aspetto del testo". Il gesto indietro, qui, torna al livello 1 e non chiude il pannello. Contenuto:
   - Dimensione: pulsanti A−/A+, passi di 1px tra 16 e 24, valore predefinito 19.
   - Carattere: Literata / Atkinson.
   - Tema: Sistema / Chiaro / Scuro.
   - "Apri sempre in lettura" per il dominio corrente.

Salva le preferenze in `SharedPreferences`. Passale alla vista lettura come secondo argomento di `lettura.show(article, prefs)`. Dal lato JS applicale con `document.documentElement.style.setProperty('--size', …)` e simili (modifica via CSSOM, non attributo `style` nell'HTML) e con una classe su `<html>` per il tema forzato. Verifica che la CSP non segnali errori.

"Apri sempre in lettura" per dominio richiede una piccola modifica a `Navigation` (modalità iniziale per dominio). Fallo solo dopo aver discusso l'impatto sui test.

---

## Fase 5 — Cronologia (nativo)

Riferimento: schermata "Cronologia" nel canvas e voce "Cronologia" nel menu di base.

### 5.1 Accesso dal menu

**Cronologia** è la prima voce del menu di base della fase 3 (icona orologio con freccia). Le due fasi si fanno insieme; se per qualche motivo il pannello non fosse ancora pronto, metti intanto "Cronologia" in cima al `PopupMenu`. La voce è attiva anche quando `nav.url == null`, a differenza delle altre, perché la cronologia non dipende dalla pagina aperta.

### 5.2 Cosa si registra

- Una voce per ogni pagina principale caricata nella vista sito: in `SiteClient.onPageFinished`, se `url == nav.url`. Si registrano URL, titolo (`site.title`, oppure l'URL se vuoto) e ora.
- Le pagine dei risultati di ricerca (fase 7) **si registrano**, con titolo "Ricerca: <testo cercato>" e, nell'elenco, una lente al posto dell'iniziale del dominio. Toccandole si ripete la ricerca.
- Quando la vista lettura mostra l'articolo, aggiorna il titolo della voce con il titolo estratto, che di solito è più pulito.
- Se la stessa URL è già stata registrata negli ultimi 30 minuti, aggiorna l'ora invece di aggiungere un duplicato.
- Solo URL `http`/`https` già accettate da `webUrl()`. Le voci più vecchie di 90 giorni si cancellano all'avvio dell'app.

**Dove:** un database SQLite locale con `SQLiteOpenHelper` della piattaforma, senza dipendenze nuove. Tabella `history(id INTEGER PRIMARY KEY, url TEXT NOT NULL, title TEXT, visited_at INTEGER NOT NULL)` con indici su `visited_at` e `url`. Scrittura e lettura in background, mai sul thread principale. Niente sincronizzazione e niente rete.

### 5.3 Schermata

Un'activity a sé (`HistoryActivity`) con lo stesso tema scuro/chiaro della barra:
- **Intestazione:** "Indietro" (48dp), titolo "Cronologia" e "Cancella cronologia" (icona cestino, 48dp).
- **Ricerca:** campo a pillola alto 48dp, colore `pill`, segnaposto "Cerca per titolo o sito". Filtra mentre scrivi (`LIKE` su titolo e URL, con un'attesa di 200ms tra un tasto e l'altro).
- **Elenco:**
  - raggruppato per giorno ("Oggi", "Ieri", poi la data estesa, es. "lunedì 1 dicembre"), con l'intestazione del gruppo in maiuscoletto 13sp colore `textMuted`;
  - ogni riga è alta almeno 64dp: un cerchio da 36dp con l'iniziale del dominio, il titolo in 16sp peso 600 su una riga con "…", e sotto `dominio · ora` in 14sp `textMuted`;
  - va bene `RecyclerView`, se è già tra le dipendenze; altrimenti `ListView`.
- **Piè di pagina:** "Resta solo su questo telefono. Le voci più vecchie di 90 giorni si cancellano da sole."
- **Cronologia vuota:** al centro, "Nessuna pagina ancora".

### 5.4 Azioni

- **Tocco su una voce:** chiude la cronologia e apre l'URL con `open(url, Origin.EXTERNAL)`, cioè in lettura, come un link arrivato da fuori.
- **Tocco lungo:** elimina la voce. Uno `Snackbar` "Voce eliminata" con **Annulla** per 5 secondi.
- **Cancella cronologia:** dialogo di conferma "Cancellare tutta la cronologia? Non si può annullare." con i pulsanti **Annulla** e **Cancella**. Solo dopo la conferma si svuota la tabella.

### 5.5 Criteri di accettazione della fase 5

- [ ] "Cronologia" compare nel menu ⋮ e funziona anche senza pagina aperta.
- [ ] Aprire tre pagine crea tre voci. Ricaricare la stessa pagina entro 30 minuti non crea duplicati.
- [ ] Il titolo della voce diventa quello dell'articolo quando la lettura è disponibile.
- [ ] La ricerca trova per parola nel titolo e per dominio.
- [ ] Il tocco riapre la pagina in lettura. Il tocco lungo elimina, e Annulla ripristina.
- [ ] "Cancella cronologia" chiede conferma e poi svuota tutto.
- [ ] Le voci con data finta più vecchia di 90 giorni spariscono al riavvio. Si prova con un test sul database, senza aspettare 90 giorni.
- [ ] Nessuna richiesta di rete legata alla cronologia.

---

## Fase 6 — Il nome in vista: schermata iniziale e Informazioni

Riferimento: nel canvas, schermate "Schermata iniziale" e "Informazioni su Prosa".

### 6.1 Marchio testuale

"Prosa" si scrive in **Literata, peso 600**, interlinea 1, spaziatura −0,02em, preceduta da una virgoletta alta "“" in colore `accent` (la stessa della vista lettura e della cartolina). Colore della parola: `text`. Non è un'immagine: è testo, così segue il tema e resta accessibile.

### 6.2 Schermata iniziale (`index.html` / `src/main.ts`, vista lettura)

È ciò che si vede aprendo Prosa dall'icona, senza un link. Oggi `index.html` mostra un segnaposto con `<h1>` e un paragrafo: sostituiscilo con:
- marchio "“Prosa" a 64px, allineato a sinistra con margini di 32px e centrato in verticale nello spazio sopra la barra;
- sotto, "Il web, da leggere." in Literata corsivo 20px, colore `--quote`;
- poi "Cerca qualcosa o scrivi un indirizzo qui sotto, oppure apri un link da un'altra app." in Atkinson 15px, colore `--muted`.

Usa le variabili e i font della fase 2. Nella barra nativa: il campo indirizzo prende il focus e mostra un anello di 2dp colore `accent`, con il segnaposto "Cerca o scrivi un indirizzo" (vedi fase 7) e l'icona lente a sinistra. Il pulsante lettura è disattivato, come già previsto dalla fase 1 con `nav.url == null`.

### 6.3 Schermata Informazioni (nativa, `InfoActivity`)

Si apre da "Informazioni su Prosa" nel menu di base. Stesso tema della barra (scuro/chiaro). Dall'alto:
1. Freccia indietro (48dp) ed etichetta "Informazioni" in `textMuted`.
2. Marchio "“Prosa" a 44sp. Sotto, "Il web, da leggere · versione X.Y.Z" (15sp, `textMuted`), con la versione letta da `BuildConfig.VERSION_NAME`/`PackageInfo`, non scritta a mano.
3. Tre paragrafi in Literata 18sp, interlinea 1,55:
   > Prosa apre ogni pagina in modalità lettura: resta il testo, composto per essere letto. Menu, banner e finestre dei cookie restano fuori.
   >
   > Se ti serve la pagina com'è, un tocco sul libro accanto all'indirizzo la mostra.
   >
   > L'articolo viene estratto qui, sul telefono: niente account, niente tracciamento, e la cronologia resta qui. Solo quando cerchi qualcosa dalla barra, la ricerca passa da DuckDuckGo.
4. Righe da 52dp separate da linee da 1dp:
   - **Caratteri: Literata, Atkinson Hyperlegible**: apre una pagina con i nomi dei font e la licenza OFL;
   - **Licenze open source**: elenco dei componenti usati, con la licenza di ciascuno letta dai rispettivi file `LICENSE`. Non scriverle a memoria;
   - **[Sito o codice del progetto]**: link esterno, che si apre in Prosa. L'URL va deciso da Andy: finché manca, la riga non si mostra.
5. In fondo, la firma: **Un'idea di Andrea Borruso**. Atkinson 15sp: "Un'idea di" in `textMuted`, "Andrea Borruso" in `text` peso 600. Padding 28dp ai lati e in basso.
   Sulla stessa riga, allineato a destra, c'è un pulsante tondo da 48dp con l'icona di una busta (tratto 1,8, sfondo `pill`, icona `text`) che apre la posta verso **aborruso+prosa@gmail.com**:
   ```kotlin
   val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:aborruso+prosa@gmail.com"))
       .putExtra(Intent.EXTRA_SUBJECT, "Prosa ${versione}")
   startActivity(Intent.createChooser(mail, null))
   ```
   Il `+` dell'indirizzo va lasciato così: nello schema `mailto:` è un carattere valido e non va codificato. `contentDescription`: "Scrivi ad Andrea Borruso". Se non c'è nessuna app di posta, cattura `ActivityNotFoundException` e mostra uno `Snackbar` con l'indirizzo e il pulsante "Copia". Non usare `resolveActivity` per il controllo: da Android 11, senza una dichiarazione `<queries>` nel manifest, può restituire null anche quando l'app di posta c'è.

Verifica che il testo dei tre paragrafi resti vero. Se cambia qualcosa (per esempio si aggiunge un servizio esterno opzionale), va aggiornato.

### 6.4 Icona dell'app

Riferimento: tavola "Icona dell'app" nel canvas. Il segno è la virgoletta "“" di Literata (peso 600, dimensione ottica 72), ricavata dal contorno vero del carattere. I file pronti sono in `design/icona/`:

| File | Uso |
|---|---|
| `prosa-icona-teal-1024.png` | sorgente raster 1024×1024 della variante scelta (A, accento) |
| `prosa-icona-teal.svg` | stessa icona in vettoriale |
| `android/ic_launcher_foreground.xml` | livello in primo piano dell'icona adattiva (virgoletta bianca, contenuta nei 66dp sicuri) |
| `android/ic_launcher_monochrome.xml` | livello monocromatico per l'icona a tema (Android 13+) |
| `android/ic_launcher.xml` | definizione dell'icona adattiva |
| `prosa-icona-scuro-*`, `prosa-icona-chiaro-*` | varianti B e C, solo come riferimento |

**Variante da usare:** A (fondo `#1E6A61`, virgoletta bianca), salvo diversa decisione di Andy.

Passi:
1. Genera le icone raster (mipmap per Android e icone di `src-tauri/icons`) dalla sorgente: `npm.cmd run tauri -- icon design/icona/prosa-icona-teal-1024.png`. Controlla quali file scrive: se sovrascrive `drawable-v24/ic_launcher_foreground.xml` o `drawable/ic_launcher_background.xml`, rimettili come al passo 2.
2. Icona adattiva (Android 8+):
   - copia `android/ic_launcher_foreground.xml` e `android/ic_launcher_monochrome.xml` in `res/drawable/`, sostituendo il foreground del template; elimina il duplicato in `drawable-v24/` se resta;
   - aggiungi in `res/values/colors.xml` `<color name="ic_launcher_background">#1E6A61</color>`;
   - copia `android/ic_launcher.xml` in `res/mipmap-anydpi-v26/` due volte, come `ic_launcher.xml` e come `ic_launcher_round.xml`;
   - elimina `drawable/ic_launcher_background.xml` del template, se non è più usato da nulla.
3. Compila, installa e verifica sul telefono: icona tonda e quadrata, sfondo chiaro e scuro, e con "Icone a tema" attivo nelle impostazioni di Android.

### 6.5 Criteri di accettazione della fase 6

- [ ] Aprendo l'app dall'icona si vede la schermata iniziale con "“Prosa", in chiaro e in scuro.
- [ ] Nel menu di base, l'ultima voce è "Informazioni su Prosa" ed è sempre attiva.
- [ ] La schermata Informazioni mostra la versione reale dell'app.
- [ ] In fondo alla schermata Informazioni compare "Un'idea di Andrea Borruso". Il pulsante busta apre l'app di posta con destinatario aborruso+prosa@gmail.com e oggetto "Prosa" seguito dalla versione.
- [ ] Nessun segnaposto tra parentesi quadre compare nell'app (la riga del sito resta nascosta finché Andy non dà l'indirizzo).
- [ ] Sotto l'icona compare "Prosa"; la virgoletta è intera e centrata con ogni forma di icona del launcher; con le icone a tema il sistema la colora.

---

## Fase 7 — Ricerca dalla barra degli indirizzi (DuckDuckGo)

Riferimento: nel canvas, "Schermata iniziale" (segnaposto e lente) e "Ricerca dalla barra · risultati".

**Decisione:** quando nella barra si scrive qualcosa che non è un indirizzo, Prosa cerca con **DuckDuckGo** e apre i risultati **dentro l'app**. Nella prima versione il motore è **fisso**: nessuna impostazione per cambiarlo, nessuna voce nei menu.

### 7.1 Indirizzo o ricerca?

Dopo il `trim()`, il testo è un **indirizzo** se:
- inizia con `http://` o `https://`; oppure
- non contiene spazi, contiene almeno un punto e la parte prima del primo `/` (l'host) finisce con un'estensione di sole lettere lunga almeno 2 (`ilpost.it`, `it.wikipedia.org/wiki/Roma`); oppure
- l'host (senza l'eventuale `:porta`) è `localhost` o un indirizzo IP.

In tutti gli altri casi è una **ricerca** (`elezioni 2027`, `meteo`, `readability mozilla`, ma anche `3.14` o `v1.2`, che hanno un punto ma non un'estensione). Agli indirizzi senza schema si antepone `https://`, come già fa `openTyped`.

Scrivi la funzione pura in `Navigation.kt` o in un file a sé, con test unitari su tutti gli esempi qui sopra.

### 7.2 La ricerca

- URL: `https://duckduckgo.com/` con `q` = testo cercato e i parametri d'aspetto della 7.5, costruito con `Uri.Builder`.
- Si apre con `open(url, Origin.INTERNAL)`.
- **Niente suggerimenti** mentre si scrive: nessuna richiesta di rete finché la persona non preme Invio.
- La pagina dei risultati non è un articolo. Mostrala direttamente come **pagina originale**, senza passare dallo stato "Preparazione della lettura…". Per farlo serve in `Navigation` una regola per "URL di ricerca", con il suo test. Il pulsante lettura mostra lo stato "lettura non disponibile" della fase 1.
- Toccando un risultato, la navigazione è interna e la modalità è ancora lettura, quindi l'articolo si apre in lettura come sempre. Verificalo con un test sulla sequenza ricerca → risultato.

### 7.3 Barra

| Situazione | Icona a sinistra | Testo nel campo |
|---|---|---|
| campo con il focus (vuoto o in modifica) | **lente** | quello che si scrive |
| pagina dei risultati DuckDuckGo, senza focus | **lente** | il **testo cercato** (dal parametro `q`), non l'URL |
| pagina `https`, senza focus | lucchetto | dominio in grassetto + percorso (fase 1) |
| pagina `http`, senza focus | nessuna | dominio + percorso |

Toccando il campo su una pagina di risultati, il campo mostra il testo cercato, tutto selezionato, pronto da modificare.

**Tasto Invio della tastiera:** resta `IME_ACTION_GO` ("Vai"). Lo stesso campo serve sia per indirizzi sia per ricerche, e una lente farebbe pensare che non si possano scrivere indirizzi. Cambiare l'azione mentre si scrive obbligherebbe a riavviare la tastiera, che sfarfalla.

Icona lente: cerchio r=7 centrato in (11,11) e manico da (20,20) a (16,16), tratto 2, estremi arrotondati, 18dp, colore `textMuted`.

### 7.4 Testi (italiano e inglese)

| Chiave | Italiano (`values-it`) | Inglese (`values`) |
|---|---|---|
| `address_hint` | Cerca o scrivi un indirizzo | Search or type an address |
| `start_hint` (schermata iniziale) | Cerca qualcosa o scrivi un indirizzo qui sotto, oppure apri un link da un'altra app. | Search for something or type an address below, or open a link from another app. |
| `about_private` | L'articolo viene estratto qui, sul telefono: niente account, niente tracciamento, e la cronologia resta qui. Solo quando cerchi qualcosa dalla barra, la ricerca passa da DuckDuckGo. | Articles are extracted here, on your phone: no account, no tracking, and your history stays here. Only when you search from the address bar does your search go through DuckDuckGo. |
| `history_search_title` | Ricerca: %1$s | Search: %1$s |

Il testo della schermata iniziale sta in `index.html`. Se l'HTML non ha già un meccanismo per le due lingue, scegli la stringa con `navigator.language`.

### 7.5 Aspetto dei risultati: parametri ufficiali di DuckDuckGo

Non si inietta CSS né JavaScript nella pagina di DuckDuckGo. L'aspetto si avvicina a Prosa solo con i **parametri URL documentati da DuckDuckGo** (pagina "URL Parameters" del loro centro assistenza). Logo, intestazione, pubblicità e tutto ciò che è loro restano come sono.

**Divieto esplicito:** non aggiungere i parametri `k1` (pubblicità) e `ko` (intestazione). La documentazione chiede di non rimuoverli negli usi che vanno oltre quello individuale, come app ed estensioni.

| Parametro | Significato | Tema scuro | Tema chiaro |
|---|---|---|---|
| `kae` | tema | `d` | `-1` |
| `k7` | sfondo | `141417` | `FAF8F4` |
| `kj` | colore intestazione | `141417` | `FAF8F4` |
| `k8` | testo | `E7E4DD` | `22201C` |
| `k9` | link | `8FD0C5` | `1E6A61` |
| `kx` | URL dei risultati | `A29E95` | `6B665D` |
| `kaa` | link visitati | `A29E95` | `6B665D` |
| `kt` | carattere | `g` (Georgia) | `g` |
| `kaf` | URL completi | `1` | `1` |
| `kac` | suggerimenti | `-1` | `-1` |
| `kl` | regione | `it-it` se la lingua del sistema è italiano, altrimenti non lo mettere | idem |

- I colori si scrivono senza `#`. Il tema è quello effettivo dell'app al momento della ricerca.
- Georgia di solito non è installata su Android: il browser userà il serif di sistema. Va bene così. Literata e Atkinson non sono disponibili per la pagina di DuckDuckGo, perché stanno solo nella nostra vista lettura.
- Costruisci l'URL con `Uri.Builder` (`appendQueryParameter` per `q` e per ogni parametro): niente concatenazioni a mano.

**Verificato il 4 dicembre 2026** nel browser, con viewport da telefono e query "readability mozilla", in tema scuro e chiaro. I parametri vengono applicati: sfondo, colori di testo e link, carattere serif e URL completi. Il logo e l'intestazione di DuckDuckGo restano visibili. Nel tema chiaro, senza `kj`, l'intestazione resta bianca: per questo `kj` è in tabella. Restano anche elementi propri di DuckDuckGo, come "Search Assist" e l'invito a provare il loro browser. Non vanno toccati.

**Riconoscere una pagina di risultati** (per 7.2, 7.3 e la cronologia): host `duckduckgo.com` e parametro `q` presente. Il testo cercato si legge da `q`.

### 7.6 Criteri di accettazione della fase 7

- [ ] `ilpost.it`, `it.wikipedia.org/wiki/Roma`, `https://example.com`, `localhost:1420`, `192.168.1.10` aprono l'indirizzo.
- [ ] `elezioni 2027`, `meteo`, `readability mozilla`, `3.14` aprono i risultati di DuckDuckGo dentro Prosa.
- [ ] Mentre si scrive non parte nessuna richiesta di rete. Verifica con `chrome://inspect` o con un proxy.
- [ ] I risultati si vedono subito come pagina originale, senza il messaggio di caricamento della lettura. Il pulsante lettura è nello stato "non disponibile".
- [ ] Un tocco su un risultato apre l'articolo in lettura.
- [ ] Sulla pagina dei risultati la barra mostra lente e testo cercato. Toccandola si può correggere la ricerca.
- [ ] Le ricerche compaiono nella cronologia come "Ricerca: …" con la lente.
- [ ] I risultati usano i colori di Prosa nel tema scuro e in quello chiaro, URL completi e niente suggerimenti. Logo, intestazione e pubblicità di DuckDuckGo restano.
- [ ] Segnaposto e testo di Informazioni sono aggiornati in italiano e in inglese.

---

## Fase 4 — Cartolina: citazione da condividere (nativo)

Riferimento: riga "Cartolina da condividere" nel canvas. Contiene la selezione, l'anteprima e tre cartoline d'esempio in grandezza reale: quadrato scuro, post 4:5 chiaro, storia 9:16 accento.

### 4.1 Ingresso: azione "Cartolina" nel menu di selezione

Crea una nuova `CartolinaActivity` e registrala nel manifest con `ACTION_PROCESS_TEXT`. È il modo standard per comparire nel menu che Android mostra sul testo selezionato:

```xml
<activity
    android:name=".CartolinaActivity"
    android:label="Cartolina"
    android:exported="true"
    android:theme="@style/Theme.lettura_browser">
    <intent-filter>
        <action android:name="android.intent.action.PROCESS_TEXT" />
        <category android:name="android.intent.category.DEFAULT" />
        <data android:mimeType="text/plain" />
    </intent-filter>
</activity>
```

- Il testo arriva in `Intent.EXTRA_PROCESS_TEXT`. Non restituire mai testo modificato: la cartolina non tocca la selezione.
- **Effetto collaterale voluto:** "Cartolina" compare anche selezionando testo in altre app. Lì la fonte non è nota (vedi 4.3).
- Da verificare sul telefono: la WebView di sistema mostra le azioni `PROCESS_TEXT` nel menu di selezione delle pagine. Controlla che "Cartolina" compaia sia in lettura sia sulla pagina originale.

### 4.2 Pulizia del testo

Prima di comporre la cartolina:
- toglie gli spazi all'inizio e alla fine;
- riduce a uno gli spazi e gli a capo consecutivi;
- toglie le virgolette iniziali e finali già presenti (`" “ ” « » '`), perché la cartolina mette la sua.

**Lunghezza:** oltre 300 caratteri l'anteprima mostra l'avviso "Una cartolina funziona meglio con una o due frasi", ma lascia procedere. Nessun troncamento automatico: non si cambiano le parole di chi scrive.

### 4.3 Fonte

Dentro l'app, titolo e URL dell'articolo corrente sono noti. Esponili da `MainActivity` in un oggetto di processo (es. `object ArticoloCorrente { var titolo; var url; var testo }`), aggiornato a ogni `lettura.show` e azzerato al cambio di pagina.

`CartolinaActivity` usa quella fonte **solo se** il testo selezionato, normalizzato come in 4.2, è contenuto nel testo dell'articolo corrente. Il testo dell'articolo si ricava dall'HTML estratto, oppure con `document.body.innerText` sulla vista visibile. Così una selezione fatta in un'altra app non riceve per errore la fonte sbagliata.

Senza fonte la cartolina mostra solo la citazione, senza blocco in basso, e il messaggio di condivisione non ha link.

### 4.4 Composizione dell'immagine

Disegna nativamente: `Bitmap.createBitmap(w, h, ARGB_8888)`, `Canvas`, `StaticLayout.Builder`. Non usare la WebView né librerie di screenshot dell'HTML.

**Font.** Android non legge i `.woff2` dei pacchetti Fontsource. Scarica i **TTF variabili** dai repository ufficiali (`github.com/googlefonts/literata` e il repository di Atkinson Hyperlegible Next), mettili in `app/src/main/assets/fonts/` con le rispettive `OFL.txt`, e caricali con `Typeface.Builder(assets, percorso).setFontVariationSettings(...)` (API 26+):

| Uso | File | Variazioni |
|---|---|---|
| Citazione | Literata corsivo variabile | `'wght' 400, 'opsz' 72` |
| Virgoletta | Literata romano variabile | `'wght' 400, 'opsz' 72` |
| Titolo articolo | Atkinson Hyperlegible Next variabile | `'wght' 600` |
| Dominio | Atkinson Hyperlegible Next variabile | `'wght' 400` |

Verifica il nome esatto dei file nei repository prima di scriverli nel codice.

**Testo:** `StaticLayout.Builder` con `setBreakStrategy(BREAK_STRATEGY_HIGH_QUALITY)`, `setHyphenationFrequency(HYPHENATION_FREQUENCY_NORMAL)`, `setLineSpacing(0f, 1.32f)`. Imposta `TextPaint.textLocale` sulla lingua dell'articolo (`lang` della pagina), con italiano come ripiego. Il testo da destra a sinistra (arabo) è gestito da `StaticLayout`; per l'arabo usa Noto Naskh Arabic, TTF dal repository `notofonts`.

**Misure** (pixel dell'immagine; corrispondono alle cartoline del canvas):

| Formato | Dimensione | Margini oriz. / vert. | Citazione (iniziale) | Allineamento verticale |
|---|---|---|---|---|
| Quadrato | 1080×1080 | 96 / 96 | 64 px | citazione in alto, fonte in basso |
| Post 4:5 | 1080×1350 | 104 / 104 | 68 px | citazione in alto, fonte in basso |
| Storia 9:16 | 1080×1920 | 120 / 260 | 76 px | blocco centrato (margini ampi per l'interfaccia delle storie) |

Gli elementi, dall'alto:
- virgoletta "“" alta 2,6 × la dimensione della citazione, colore `mark`;
- 12 px di spazio, poi la citazione in corsivo;
- almeno 72 px di spazio;
- una barretta 64×4 px colore `mark`, poi 16 px di spazio;
- titolo dell'articolo a 34 px, peso 600, al massimo 2 righe con "…";
- 8 px di spazio, poi il dominio senza `www.` a 30 px, colore `muted`.

**Adattamento:** se il blocco non entra, riduci la citazione di 4 px alla volta fino a un minimo di 40 px. Sotto il minimo, mantieni 40 px e lascia che l'avviso di 4.2 faccia il suo lavoro (l'utente può tornare indietro e selezionare meno testo).

**Temi:**

| Tema | `bg` | `text` | `mark` | `muted` |
|---|---|---|---|---|
| Scuro | `#141417` | `#E7E4DD` | `#8FD0C5` | `#A29E95` |
| Chiaro | `#FAF8F4` | `#22201C` | `#1E6A61` | `#6B665D` |
| Accento | `#1E6A61` | `#FFFFFF` | `#8FD0C5` | `#CFE9E4` |

Contrasto (WCAG), calcolato: testo 14,5 / 15,3 / 6,4; testo secondario 6,9 / 5,4 / 5,0. Tutti sopra 4,5:1. La virgoletta e la barretta sono decorative.

### 4.5 Schermata di anteprima

Layout come nella schermata "Cartolina · anteprima" del canvas: sfondo `#0E0E10`, pulsante chiudi e titolo "Cartolina" in alto, anteprima al centro, poi:
- **Formato:** tre opzioni a pillola (Quadrato, Post 4:5, Storia).
- **Tema:** tre cerchi da 48dp con il colore di fondo di ogni tema; quello scelto ha un anello da 3dp colore `accent`.
- **Salva** (contorno) e **Condividi** (pieno `accent`), alti 52dp.
- Sotto, la nota "Il link all'articolo viene aggiunto al messaggio", solo se c'è una fonte.

L'anteprima è la stessa bitmap a piena risoluzione mostrata in un `ImageView` (`scaleType="fitCenter"`), rigenerata a ogni cambio di opzione. Componi su un thread in background e aggiorna l'immagine sul thread principale. La `contentDescription` dell'immagine è il testo della citazione.

Ricorda l'ultimo formato e tema scelti (`SharedPreferences`). Valori predefiniti: Quadrato e tema del sistema (scuro o chiaro).

### 4.6 Condividi e salva

- **Condividi:**
  - salva il PNG in `cacheDir/cartoline/cartolina-<timestamp>.png`. `file_paths.xml` ha già `cache-path` su `.`, quindi il `FileProvider` (`${applicationId}.fileprovider`) lo copre;
  - componi un `ACTION_SEND` con `type = "image/png"`, `EXTRA_STREAM` = URI del provider, `ClipData` con lo stesso URI e `FLAG_GRANT_READ_URI_PERMISSION`;
  - se c'è la fonte, `EXTRA_TEXT` = `"<titolo> — <url>"`;
  - apri con `Intent.createChooser`;
  - all'apertura di una nuova cartolina, cancella i file più vecchi di 24 ore in quella cartella.
- **Salva:**
  - `MediaStore.Images.Media` con `RELATIVE_PATH = "Pictures/Lettura"` e `IS_PENDING` 1 → scrivi → 0. Su API 29+ non servono permessi;
  - conferma con uno `Snackbar`: "Salvata in Immagini › Lettura".

Nessuna rete, nessun servizio esterno.

### 4.7 Criteri di accettazione della fase 4

- [ ] Selezionando testo nella vista lettura, "Cartolina" compare nel menu di selezione; idem sulla pagina originale e in un'altra app.
- [ ] Da un articolo nell'app la cartolina mostra titolo e dominio corretti. Da un'altra app non mostra nessuna fonte.
- [ ] I tre formati e i tre temi corrispondono alle cartoline del canvas (font, margini, colori).
- [ ] Un testo lungo si riduce fino a 40 px senza uscire dai margini. Oltre 300 caratteri compare l'avviso.
- [ ] Condividi apre il menu di sistema con immagine e, se c'è la fonte, il link nel testo.
- [ ] Salva mette l'immagine in Immagini › Lettura, senza chiedere permessi.
- [ ] TalkBack legge la citazione sull'anteprima e le etichette di formato e tema.
