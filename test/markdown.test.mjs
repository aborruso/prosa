import assert from 'node:assert/strict';
import { test } from 'node:test';
import { toMarkdown } from '../src/markdown.ts';

test('the article becomes Markdown with headings, lists and links, without pictures', () => {
  const md = toMarkdown('<h2>Il porto</h2><p>Testo con un <a href="https://example.test/a">link</a>.</p><ul><li>uno</li><li>due</li></ul><p><img src="https://example.test/p.jpg" alt="foto"></p>');
  assert.match(md, /^## Il porto/m);
  assert.match(md, /\[link\]\(https:\/\/example\.test\/a\)/);
  assert.match(md, /^-\s+uno$/m);
  assert.doesNotMatch(md, /p\.jpg|!\[/);
});

test('captions of images go with the images; captions of tables and code stay (issue #190)', () => {
  const md = toMarkdown(`<figure><img src="https://example.test/faro.jpg" alt=""><figcaption>Il Faro di Punta Imperatore</figcaption></figure>
    <figure><table><tr><td>1</td></tr></table><figcaption>Tabella dei fari</figcaption></figure>
    <figure><pre><code>x = 1</code></pre><figcaption>Codice di esempio</figcaption></figure><p>testo</p>`);
  assert.doesNotMatch(md, /Punta Imperatore/);
  assert.match(md, /Tabella dei fari/);
  assert.match(md, /Codice di esempio/);
});
