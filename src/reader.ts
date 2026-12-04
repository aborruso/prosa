import { Readability } from '@mozilla/readability';
import createDOMPurify from 'dompurify';

export function webUrl(value: string, base?: string): URL | null {
  try {
    const url = new URL(value, base);
    if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password) return null;
    return url;
  } catch {
    return null;
  }
}

export function extractArticle(page: Document) {
  const copy = page.cloneNode(true) as Document;
  return new Readability(copy, { maxElemsToParse: 30_000 }).parse();
}

export function renderArticle(html: string, pageUrl: string, target: HTMLElement) {
  const purifier = createDOMPurify(target.ownerDocument.defaultView!);
  const fragment = purifier.sanitize(html, {
    ALLOWED_TAGS: ['a', 'abbr', 'article', 'b', 'blockquote', 'br', 'caption', 'code', 'dd', 'div', 'dl', 'dt', 'em', 'figcaption', 'figure', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'hr', 'i', 'li', 'ol', 'p', 'pre', 's', 'section', 'small', 'span', 'strong', 'sub', 'sup', 'table', 'tbody', 'td', 'th', 'thead', 'tr', 'ul'],
    ALLOWED_ATTR: ['href', 'lang', 'dir', 'colspan', 'rowspan'],
    ALLOW_DATA_ATTR: false,
    ALLOW_ARIA_ATTR: false,
    RETURN_DOM_FRAGMENT: true,
  });

  for (const link of fragment.querySelectorAll('a[href]')) {
    const url = webUrl(link.getAttribute('href')!, pageUrl);
    if (url) link.setAttribute('href', url.href);
    else link.removeAttribute('href');
  }
  target.replaceChildren(fragment);
}
