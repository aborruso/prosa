import './styles.css';
import type { Lead } from './images';
import { renderArticle } from './reader';

type Article = { title: string; content: string; url: string; allowedImages?: string[]; lead?: Lead | null; lang?: string; dir?: string; byline?: string; published?: string };
type Prefs = { size: number; font: string; theme: string; images: boolean };
// Injected by MainActivity only into this local page (origin http://tauri.localhost).
declare const letturaNative: { postMessage(message: string): void } | undefined;

const main = document.querySelector('main')!;
// The few words of this view follow the system language: Italian, or English for any other.
const italian = navigator.language.toLowerCase().startsWith('it');
const text = italian
  ? { minutes: 'min di lettura', otherSite: ' (altro sito)', loading: 'Caricamento dell’articolo…', tagline: 'Il web, da leggere.', help: 'Cerca qualcosa o scrivi un indirizzo qui sotto, oppure apri un link da un’altra app.', limits: 'Prosa legge solo ciò che il sito mostra a tutti: non aggira i paywall. Per gli articoli riservati agli abbonati, e per le pagine che non sono articoli, mostra la pagina originale.' }
  : { minutes: 'min read', otherSite: ' (other site)', loading: 'Loading the article…', tagline: 'The web, for reading.', help: 'Search for something or type an address below, or open a link from another app.', limits: 'Prosa reads only what a site shows to everyone: it does not get around paywalls. For subscriber-only articles, and for pages that are not articles, it shows the original page.' };
document.documentElement.lang = italian ? 'it' : 'en';
main.querySelector('.tagline')!.textContent = text.tagline;
main.querySelector('.help')!.textContent = text.help;
main.querySelector('.limits')!.textContent = text.limits;
const send = (message: string) => typeof letturaNative !== 'undefined' && letturaNative.postMessage(message);

let shown: { article: Article; prefs: Prefs } | null = null; // the article on screen

/** Text size, typeface and forced theme, through CSSOM and a class on <html> (no style attribute in the HTML). */
function style(prefs: Prefs) {
  // Images turned on or off: the article is drawn again, at the same paragraph (issue #189).
  if (shown && shown.prefs.images !== prefs.images) {
    const blocks = [...main.querySelectorAll('h1, h2, h3, h4, p, li, pre, table')];
    const at = blocks.findIndex((block) => block.getBoundingClientRect().bottom > 0);
    lettura.show(shown.article, prefs);
    const again = main.querySelectorAll('h1, h2, h3, h4, p, li, pre, table')[at];
    if (at > 0 && again) scrollTo(0, scrollY + again.getBoundingClientRect().top);
    return;
  }
  if (shown) shown.prefs = prefs;
  const root = document.documentElement;
  root.style.setProperty('--size', `${prefs.size}px`);
  root.style.setProperty('--font-text', prefs.font === 'atkinson' ? 'var(--font-ui)' : '"Literata", Georgia, serif');
  root.classList.toggle('light', prefs.theme === 'light');
  root.classList.toggle('dark', prefs.theme === 'dark');
}

const lettura = {
  style,
  show(article: Article, prefs: Prefs, scrollY = 0) {
    shown = null;
    style(prefs);
    shown = { article, prefs };
    const title = document.createElement('h1');
    title.textContent = article.title;
    const body = document.createElement('article');
    renderArticle(article.content, article.url, body, text.otherSite, prefs.images ? article.allowedImages ?? [] : undefined, article.lead ?? undefined);
    // The article's own language and direction, for hyphenation, screen readers and right-to-left scripts; the meta
    // line stays in the interface language.
    for (const element of [title, body]) {
      if (article.lang) element.lang = article.lang;
      if (article.dir) element.dir = article.dir;
    }
    // "domain · author · date · N min read", from the rendered text at 200 words a minute; author and date only when
    // the page gives them, the date written in the interface language.
    const words = (body.textContent ?? '').split(/\s+/).filter(Boolean).length;
    // A date without a time (2026-12-05) is a calendar day: written as it is, not moved to the local time zone.
    const published = article.published ?? '';
    const dayOnly = /^\d{4}-\d{2}-\d{2}$/.test(published);
    const date = new Date(published);
    // No line break inside the date or the reading time; the author may wrap.
    const together = (value: string) => value.replace(/ /g, ' ');
    const domain = new URL(article.url).hostname.replace(/^www\./, '');
    // A byline that is only the site's name (balarm.it) repeats the domain.
    const letters = (value: string) => value.toLowerCase().replace(/[^\p{L}\p{N}]/gu, '');
    const byline = article.byline?.replace(/\s+/g, ' ').trim() ?? '';
    const meta = document.createElement('p');
    meta.className = 'meta';
    meta.textContent = [
      domain,
      letters(byline) === letters(domain) ? '' : byline,
      isNaN(date.getTime()) ? '' : together(date.toLocaleDateString(italian ? 'it' : 'en',
        { day: 'numeric', month: 'long', year: 'numeric', timeZone: dayOnly ? 'UTC' : undefined })),
      together(`${Math.max(1, Math.ceil(words / 200))} ${text.minutes}`),
    ].filter(Boolean).join(' · ');
    main.classList.remove('start');
    main.replaceChildren(title, meta, body);
    document.title = article.title;
    scrollTo(0, scrollY); // where the reader left it, when coming back
  },
  loading() {
    shown = null;
    const note = document.createElement('p');
    note.textContent = text.loading;
    main.classList.remove('start');
    main.replaceChildren(note);
  },
};
(window as unknown as { lettura: object }).lettura = lettura;

// Article links never navigate this view: the native side opens them in the site view.
document.addEventListener('click', (event) => {
  const link = (event.target as Element).closest('a[href]') as HTMLAnchorElement | null;
  if (!link) return;
  event.preventDefault();
  send(link.href);
});

send('ready');
