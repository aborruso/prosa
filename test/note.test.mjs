import assert from 'node:assert/strict';
import { test } from 'node:test';
import { JSDOM } from 'jsdom';
import { parse } from 'yaml';
import { declared, isoDate, note, noteFileName, wordCount } from '../src/note.ts';

/** The frontmatter of a note, read by a real YAML parser, and the text after it. */
function split(text) {
  const match = /^---\n([\s\S]*?)\n---\n\n([\s\S]*)$/.exec(text);
  assert.ok(match, 'the note starts with a frontmatter block');
  return { meta: parse(match[1]), body: match[2] };
}

const article = {
  title: 'Il porto: "nuovo" piano # 2026',
  url: 'https://www.example.test/porto?id=1#top',
  content: '<p>Il porto <a href="https://example.test/a">cresce</a> ancora.</p><p><img src="https://example.test/p.jpg" alt="P"></p>',
  byline: 'Anna  Rossi\n',
  published: '2026-12-07T23:30:00+01:00',
  lang: 'it',
  siteName: 'Example Notizie',
  description: 'Il porto cresce: ecco perché',
  tags: ['porto', 'Napoli'],
  created: '2026-12-08',
};

test('a note is valid YAML whatever the title holds, then the title as a heading and the text (#221)', () => {
  const { meta, body } = split(note(article));
  assert.deepEqual(meta, {
    title: 'Il porto: "nuovo" piano # 2026',
    source: 'https://www.example.test/porto?id=1#top',
    author: 'Anna Rossi',
    published: '2026-12-07', // the day written in the date, not moved by time zones
    created: '2026-12-08',
    description: 'Il porto cresce: ecco perché',
    tags: ['porto', 'Napoli'],
    site: 'Example Notizie',
    lang: 'it',
    word_count: 4,
  });
  assert.match(body, /^# Il porto: "nuovo" piano # 2026\n\nIl porto \[cresce\]\(https:\/\/example\.test\/a\) ancora\./);
  assert.doesNotMatch(body, /p\.jpg|!\[/); // the same text as "Share text": no pictures
});

test('a field the page does not give is left out, never invented', () => {
  const { meta } = split(note({ title: 'T', url: 'https://www.example.test/a', content: '<p>Testo.</p>', published: 'ieri', tags: [' ', ''], created: '2026-12-08' }));
  assert.deepEqual(Object.keys(meta), ['title', 'source', 'created', 'word_count']);
});

test('description and tags only as the page declares them', () => {
  const page = (head) => new JSDOM(`<html><head>${head}</head><body><p>Primo paragrafo, che non è una descrizione.</p></body></html>`).window.document;
  assert.deepEqual(declared(page('')), { description: '', tags: [] });
  assert.deepEqual(declared(page('<meta property="og:description" content=" Il porto  cresce "><meta name="keywords" content="porto, Napoli,, porto">')),
    { description: 'Il porto  cresce', tags: ['porto', 'Napoli'] });
  // article:tag comes before keywords
  assert.deepEqual(declared(page('<meta name="description" content="D"><meta property="article:tag" content="mare"><meta name="keywords" content="altro">')),
    { description: 'D', tags: ['mare'] });
});

test('dates become YYYY-MM-DD, or nothing when they cannot be read', () => {
  assert.equal(isoDate('2026-12-07'), '2026-12-07');
  assert.equal(isoDate('2026-12-08T00:30:00+01:00'), '2026-12-08');
  assert.match(isoDate('Mon, 07 Dec 2026 10:00:00 GMT'), /^2026-12-0[67]$/);
  assert.equal(isoDate('ieri: aggiornato'), '');
  assert.equal(isoDate(''), '');
});

test('the word count leaves out addresses and Markdown marks', () => {
  assert.equal(wordCount('## Titolo\n\n- uno [due](https://x.test/a/b) — tre'), 4);
});

test('file names start with the day, are in snake_case without accents, and stay short', () => {
  assert.equal(noteFileName('Markdown', '2026-12-08'), '2026-12-08_markdown.md');
  assert.equal(noteFileName('Il porto: "nuovo" piano #2 [bozza]?', '2026-12-08'), '2026-12-08_il_porto_nuovo_piano_2_bozza.md');
  assert.equal(noteFileName('Perché l’Italia è così — Über Straße', '2026-12-08'), '2026-12-08_perche_l_italia_e_cosi_uber_straße.md');
  assert.equal(noteFileName('Новый мир', '2026-12-08'), '2026-12-08_новый_мир.md');
  assert.equal(noteFileName('नमस्ते दुनिया', '2026-12-08'), '2026-12-08_नमस्ते_दुनिया.md');
  assert.equal(noteFileName('مَرْحَبًا بالعالم', '2026-12-08'), '2026-12-08_مَرْحَبًا_بالعالم.md');
  assert.equal(noteFileName('สวัสดีชาวโลก', '2026-12-08'), '2026-12-08_สวัสดีชาวโลก.md');
  assert.equal(noteFileName('   ', '2026-12-08'), '2026-12-08_prosa.md');
  assert.equal(noteFileName('a'.repeat(200), '2026-12-08'), `2026-12-08_${'a'.repeat(80)}.md`);
  assert.equal(noteFileName(`${'a'.repeat(79)} b`, '2026-12-08'), `2026-12-08_${'a'.repeat(79)}.md`);
});
