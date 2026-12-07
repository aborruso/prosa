// Writes the latest release's version, date and APK size into the site's pages, when GitHub Pages publishes them
// (.github/workflows/pages.yml), so that visitors' browsers never ask api.github.com.
// In the pages each value is an empty <span data-release="version|date|size"></span>, inside an element marked
// data-release-line hidden: filled here, the line is shown; in a local copy of site/ it stays hidden.
// Usage: gh release view --json tagName,publishedAt,assets > release.json && node scripts/release-info.mjs release.json site
import { readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';

/** The page with the release's values, in the page's language. Throws if a value is left empty. */
export function fill(html, release) {
  const lang = html.match(/<html lang="([^"]+)"/)[1];
  const apk = release.assets.find((asset) => asset.name.endsWith('.apk'));
  if (!apk) throw new Error(`no .apk in release ${release.tagName}`);
  const values = {
    version: release.tagName.replace(/^v/, ''),
    date: new Intl.DateTimeFormat(lang, { dateStyle: 'long', timeZone: 'UTC' }).format(new Date(release.publishedAt)),
    size: `${new Intl.NumberFormat(lang, { maximumFractionDigits: 1 }).format(apk.size / 1e6)} MB`,
  };
  const out = html
    .replace(/<span data-release="(\w+)"><\/span>/g, (_, key) => `<span data-release="${key}">${values[key]}</span>`)
    .replaceAll(' data-release-line hidden', ' data-release-line');
  if (/<span data-release="\w+">(undefined)?<\/span>|data-release-line hidden/.test(out)) throw new Error('a release value is left empty');
  return out;
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [releaseFile, siteDir] = process.argv.slice(2);
  const release = JSON.parse(readFileSync(releaseFile, 'utf8'));
  for (const file of readdirSync(siteDir, { recursive: true }).filter((f) => f.endsWith('.html'))) {
    const path = join(siteDir, file);
    const html = readFileSync(path, 'utf8');
    if (html.includes('data-release')) writeFileSync(path, fill(html, release));
  }
}
