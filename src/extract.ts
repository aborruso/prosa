import { toMarkdown } from './markdown';
import { extractArticle, fullTitle, isConsentWall, isPaywalled, isStillLoading, isSubscriberPreview, mayBeArticle, plainTitle } from './reader';

// Runs inside the remote page through evaluateJavascript; the native side reads the returned object.
// null means: show the original page (not an article, a consent wall to answer there, or a subscribers' preview).
// 'loading': the WebView said the page had finished before its document was there (no body yet); ask again later.
export function extract() {
  if (isStillLoading(document)) return 'loading';
  if (!mayBeArticle(document) || isConsentWall(document)) return null;
  const article = extractArticle(document);
  if (!article?.content || isSubscriberPreview(document, article.textContent ?? '')) return null;
  return { title: fullTitle(plainTitle(article.title ?? document.title, document), document), content: article.content, url: location.href, lang: document.documentElement.lang, dir: article.dir ?? '', byline: article.byline ?? '', published: article.publishedTime ?? '' };
}

// Some consent managers (Sourcepoint) add their wall after the page has loaded: the native side asks again.
export function wall() {
  return isConsentWall(document);
}

// "Share text": the extracted article's HTML as Markdown.
export function markdown(html: string) {
  return toMarkdown(html);
}

// Asked when reading is unavailable and the person taps the book: why, in one line.
export function paywall() {
  return isPaywalled(document);
}
