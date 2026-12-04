import { isProbablyReaderable } from '@mozilla/readability';
import { extractArticle, isConsentWall, isPaywalled } from './reader';

// Runs inside the remote page through evaluateJavascript; the native side reads the returned object.
// null means: show the original page (not an article, or a consent wall to answer there).
export function extract() {
  if (!isProbablyReaderable(document) || isConsentWall(document)) return null;
  const article = extractArticle(document);
  if (!article?.content) return null;
  return { title: article.title ?? document.title, content: article.content, url: location.href, lang: document.documentElement.lang };
}

// Some consent managers (Sourcepoint) add their wall after the page has loaded: the native side asks again.
export function wall() {
  return isConsentWall(document);
}

// Asked when reading is unavailable and the person taps the book: why, in one line.
export function paywall() {
  return isPaywalled(document);
}
