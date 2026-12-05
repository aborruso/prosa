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
