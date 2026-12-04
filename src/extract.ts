import { isProbablyReaderable } from '@mozilla/readability';
import { extractArticle } from './reader';

// Runs inside the remote page through evaluateJavascript; the native side reads the returned object.
export function extract() {
  if (!isProbablyReaderable(document)) return null;
  const article = extractArticle(document);
  if (!article?.content) return null;
  return { title: article.title ?? document.title, content: article.content, url: location.href };
}
