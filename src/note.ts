import { toMarkdown } from './markdown.ts';

// "Save as Markdown" (#221): the article as a Markdown note with a YAML frontmatter, for a notes app such as
// Obsidian. Every value comes from the page or from the day of saving: a field the page does not give is left out.

/** What a note needs: the extracted article and the day it is saved. */
export type NoteInput = {
  title: string;
  url: string;
  content: string; // the article's HTML, as the reading view shows it
  byline?: string;
  published?: string;
  lang?: string;
  siteName?: string;
  description?: string; // only as the page declares it, see declared()
  tags?: string[]; // likewise
  created: string; // the day of saving, YYYY-MM-DD, in the phone's time zone
};

/**
 * The description and tags the page declares in its own metadata. Readability's excerpt is not used: without a
 * declared description it is the article's first paragraph, a value the page did not give.
 */
export function declared(doc: Document): { description: string; tags: string[] } {
  const meta = (selector: string) => doc.querySelector<HTMLMetaElement>(selector)?.content?.trim() ?? '';
  const description = meta('meta[name="description"]') || meta('meta[property="og:description"]') || meta('meta[name="twitter:description"]');
  let tags = [...doc.querySelectorAll<HTMLMetaElement>('meta[property="article:tag"]')].map((tag) => tag.content);
  if (!tags.length) tags = meta('meta[name="keywords"]').split(',');
  return { description, tags: [...new Set(tags.map((tag) => tag.replace(/\s+/g, ' ').trim()).filter(Boolean))] };
}

/** A YAML double-quoted scalar: a JSON string is one, so a title with colons, quotes or # stays valid. */
const quoted = (value: string) => JSON.stringify(value.replace(/\s+/g, ' ').trim());

/** A date as YYYY-MM-DD: the day written at its start if it has one, else the day it reads as; '' when unreadable. */
export function isoDate(value: string | undefined): string {
  const text = (value ?? '').trim();
  const written = /^(\d{4}-\d{2}-\d{2})/.exec(text);
  if (written) return written[1];
  const time = Date.parse(text);
  if (!text || Number.isNaN(time)) return '';
  const day = new Date(time);
  return `${day.getFullYear()}-${String(day.getMonth() + 1).padStart(2, '0')}-${String(day.getDate()).padStart(2, '0')}`;
}

/** Words of the text only: link addresses and Markdown marks do not count. */
export function wordCount(markdown: string): number {
  const text = markdown.replace(/\[([^\]]*)\]\([^)]*\)/g, '$1');
  return text.split(/\s+/).filter((word) => /[\p{L}\p{N}]/u.test(word)).length;
}

/**
 * The note: a YAML frontmatter with the fields Obsidian Web Clipper uses (title, source, author, published, created,
 * description, tags) plus site, lang and word_count, then the title as a heading and the text as "Share text" makes it.
 */
export function note(input: NoteInput): string {
  const body = toMarkdown(input.content, input.url);
  const optional = (value: string | undefined) => (value?.trim() ? quoted(value) : undefined);
  const tags = (input.tags ?? []).map((tag) => tag.trim()).filter(Boolean);
  const fields: [string, string | number | undefined][] = [
    ['title', quoted(input.title)],
    ['source', quoted(input.url)],
    ['author', optional(input.byline)],
    ['published', optional(isoDate(input.published))],
    ['created', quoted(input.created)],
    ['description', optional(input.description)],
    ['tags', tags.length ? tags.map((tag) => `\n  - ${quoted(tag)}`).join('') : undefined],
    ['site', optional(input.siteName)],
    ['lang', optional(input.lang)],
    ['word_count', wordCount(body)],
  ];
  const yaml = fields.filter(([, value]) => value !== undefined).map(([key, value]) => `${key}:${String(value).startsWith('\n') ? '' : ' '}${value}`).join('\n');
  const title = input.title.replace(/\s+/g, ' ').trim();
  return `---\n${yaml}\n---\n\n${title ? `# ${title}\n\n` : ''}${body}\n`;
}

/**
 * A file name from the day and the title, in snake_case so that it works in a terminal, a script, an address or a sync
 * tool: lower case, words (letters with their marks, and digits) joined by "_", accents dropped from Latin letters; at most 80 after the day.
 */
export function noteFileName(title: string, created: string): string {
  const plain = title.normalize('NFD').replace(/([a-z])\p{M}+/giu, '$1').normalize('NFC').toLowerCase();
  const words = plain.match(/[\p{L}\p{M}\p{N}]+/gu) ?? [];
  const capped = [...words.join('_')].slice(0, 80).join('').replace(/_+$/, '');
  return `${created}_${capped || 'prosa'}.md`;
}
