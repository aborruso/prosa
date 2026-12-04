import assert from 'node:assert/strict';
import { test } from 'node:test';
import { JSDOM } from 'jsdom';
import { extractArticle, renderArticle } from '../src/reader.ts';

test('Readability works on a copy of the page', () => {
  const paragraph = 'Questo è il testo principale dell’articolo, scritto per verificare la modalità lettura. '.repeat(20);
  const { window } = new JSDOM(`<html><head><title>Una notizia</title></head><body><article><p>${paragraph}</p><a href="../notizie">Altre notizie</a></article></body></html>`, { url: 'https://example.test/oggi/articolo' });
  const before = window.document.documentElement.outerHTML;
  const article = extractArticle(window.document);
  assert.match(article.textContent, /testo principale dell’articolo/);
  assert.match(article.content, /href="https:\/\/example\.test\/notizie"/);
  assert.equal(window.document.documentElement.outerHTML, before);
});

test('rendering resolves relative URLs and strips active or remote elements', () => {
  const { window } = new JSDOM('<article></article>');
  const target = window.document.querySelector('article');
  renderArticle(`<p onclick="alert(1)"><a href="../next">next</a> <a href="javascript:alert(1)">bad</a>
    <a href="mailto:test@example.test">mail</a><script>alert(1)</script><iframe src="https://example.test"></iframe>
    <img src="https://example.test/pixel"><form action="https://example.test"><input></form></p>`,
  'https://example.test/news/item', target);
  assert.equal(target.querySelector('a').href, 'https://example.test/next');
  assert.equal(target.querySelectorAll('a[href]').length, 1);
  assert.equal(target.querySelector('[onclick], script, iframe, img, form, input'), null);
});
