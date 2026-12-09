// Refreshes the filter lists that block trackers and ads (issue #193): downloads them, saves them unmodified in the
// app's assets, rewrites SOURCES and prints what changed. Stops, writing nothing, if a download fails or if the licence
// line in a list's header (or uBlock Origin's LICENSE) changed. Run by hand: npm run filter-lists.
import { mkdirSync, readFileSync, rmSync, writeFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';

const dir = 'src-tauri/gen/android/app/src/main/assets/adblock';
const easylist = { 'easylist.txt': 'https://easylist.to/easylist/easylist.txt',
  'easyprivacy.txt': 'https://easylist.to/easylist/easyprivacy.txt',
  'easylistitaly.txt': 'https://easylist-downloads.adblockplus.org/easylistitaly.txt' };
// uBlock Origin: these three and every file they include with "!#include", from one commit of uAssets.
const ubo = ['filters.txt', 'privacy.txt', 'unbreak.txt'];

async function get(url) {
  const response = await fetch(url);
  if (!response.ok) throw new Error(`${url}: ${response.status} ${response.statusText}`);
  return response.text();
}

const commit = (await (await fetch('https://api.github.com/repos/uBlockOrigin/uAssets/commits/master')).json()).sha;
if (!/^[0-9a-f]{40}$/.test(commit ?? '')) throw new Error('uAssets: no commit for master');
const raw = `https://raw.githubusercontent.com/uBlockOrigin/uAssets/${commit}`;

const files = new Map(); // path under assets/adblock -> text
for (const [name, url] of Object.entries(easylist)) files.set(name, await get(url));
const todo = [...ubo];
while (todo.length) {
  const name = todo.shift();
  if (files.has(`ubo/${name}`)) continue;
  const text = await get(`${raw}/filters/${name}`);
  files.set(`ubo/${name}`, text);
  for (const [, rest] of text.matchAll(/^!#include (.*)/gm)) {
    const included = rest.trim(); // the whole rest of the line, as the app reads it (src-tauri/src/lib.rs)
    // A bare file name: it becomes both the address and the path written, so nothing may lead elsewhere.
    if (!/^[\w.-]+\.txt$/.test(included)) throw new Error(`ubo/${name}: unexpected include "${included}". Nothing written.`);
    todo.push(included);
  }
}
files.set('ubo/LICENSE', await get(`${raw}/LICENSE`));

const old = (path) => (existsSync(join(dir, path)) ? readFileSync(join(dir, path), 'utf8') : null);
const licence = (text) => text.split('\n').slice(0, 40).find((l) => /^! Licen[cz]/.test(l)) ?? '';
for (const [path, text] of files) {
  const before = old(path);
  if (before === null) continue;
  if (path === 'ubo/LICENSE' ? before !== text : licence(before) !== licence(text)) {
    throw new Error(`${path}: the licence changed (${licence(before) || 'LICENSE'} -> ${licence(text) || 'LICENSE'}). Nothing written.`);
  }
}

const rules = (text) => new Set(text.split('\n').filter((l) => l.trim() && !l.startsWith('!')));
console.log(`| List | Added | Removed | Size |\n|---|---|---|---|`);
for (const [path, text] of files) {
  if (path === 'ubo/LICENSE') continue;
  const before = rules(old(path) ?? '');
  const after = rules(text);
  const added = [...after].filter((r) => !before.has(r)).length;
  const removed = [...before].filter((r) => !after.has(r)).length;
  console.log(`| ${path}${old(path) === null ? ' (new)' : ''} | ${added} | ${removed} | ${(text.length / 1e6).toFixed(2)} MB |`);
}

rmSync(join(dir, 'ubo'), { recursive: true, force: true });
mkdirSync(join(dir, 'ubo'), { recursive: true });
for (const [path, text] of files) writeFileSync(join(dir, path), text);

const today = new Date().toISOString().slice(0, 10);
const version = (name) => files.get(name).match(/^! Version: (\S+)/m)?.[1] ?? '';
const licences = 'GPL-3.0-or-later OR CC-BY-SA-3.0';
writeFileSync(join(dir, 'SOURCES'), `Filter lists for blocking trackers and ads (issue #191). Shipped unmodified; Prosa contacts no one to update them.
Downloaded on ${today} with scripts/filter-lists.mjs. Licences: LICENSE-easylist, ubo/LICENSE.

${Object.entries(easylist).map(([name, url]) => `${name.padEnd(20)}${url.padEnd(67)}${licences}   Version ${version(name)}`).join('\n')}
ubo/*.txt           https://github.com/uBlockOrigin/uAssets/tree/${commit}/filters   GPL-3.0   commit ${commit}
                    filters.txt and the files it includes (ads), privacy.txt and resource-abuse.txt (trackers), unbreak.txt (exceptions)
`);
console.log(`\n${files.size} files written to ${dir}, uAssets commit ${commit}. Next: cargo test in src-tauri.`);
