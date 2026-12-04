import './styles.css';
import { renderArticle } from './reader';

type Article = { title: string; content: string; url: string };
// Injected by MainActivity only into this local page (origin http://tauri.localhost).
declare const letturaNative: { postMessage(message: string): void } | undefined;

const main = document.querySelector('main')!;
const send = (message: string) => typeof letturaNative !== 'undefined' && letturaNative.postMessage(message);

(window as unknown as { lettura: object }).lettura = {
  show(article: Article) {
    const title = document.createElement('h1');
    title.textContent = article.title;
    const body = document.createElement('article');
    renderArticle(article.content, article.url, body);
    // "domain · N min di lettura", from the rendered text at 200 words a minute.
    const words = (body.textContent ?? '').split(/\s+/).filter(Boolean).length;
    const meta = document.createElement('p');
    meta.className = 'meta';
    meta.textContent = `${new URL(article.url).hostname.replace(/^www\./, '')} · ${Math.max(1, Math.ceil(words / 200))} min di lettura`;
    main.replaceChildren(title, meta, body);
    document.title = article.title;
    scrollTo(0, 0);
  },
  loading() {
    const note = document.createElement('p');
    note.textContent = 'Caricamento dell’articolo…';
    main.replaceChildren(note);
  },
};

// Article links never navigate this view: the native side opens them in the site view.
document.addEventListener('click', (event) => {
  const link = (event.target as Element).closest('a[href]') as HTMLAnchorElement | null;
  if (!link) return;
  event.preventDefault();
  send(link.href);
});

send('ready');
