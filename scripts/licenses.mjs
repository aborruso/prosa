// Copies the licence texts of the components shipped in the app into its assets, for the "Open source licences" screen.
// Texts are read from each component's own files: node_modules, the Cargo registry (via cargo metadata), the Gradle cache
// (dependency tree and POMs) and the fonts folder. Needs JAVA_HOME and ANDROID_HOME, as the Android build does.
import { copyFileSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync, existsSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { homedir } from 'node:os';
import { dirname, join } from 'node:path';

const out = 'src-tauri/gen/android/app/src/main/assets/licenses';
rmSync(out, { recursive: true, force: true });
mkdirSync(out, { recursive: true });
const entries = [];
// Identical texts (the same Apache 2.0 for a hundred components) are written once, named by their hash.
const add = (name, license, files) => addText(name, license, files.map((f) => readFileSync(f, 'utf8').trim()).join('\n\n----------\n\n'));
const addText = (name, license, text) => {
  const file = `${createHash('sha256').update(text).digest('hex').slice(0, 16)}.txt`;
  writeFileSync(join(out, file), text);
  entries.push({ name, license, file });
};

// JavaScript, in the reader view and the injected extraction script.
for (const pkg of ['@mozilla/readability', 'dompurify', 'tldts', 'tldts-core', 'turndown']) {
  const dir = `node_modules/${pkg}`;
  const { version, license } = JSON.parse(readFileSync(`${dir}/package.json`, 'utf8'));
  add(`${pkg} ${version}`, license, readdirSync(dir).filter((f) => /^LICEN[CS]E/i.test(f)).map((f) => `${dir}/${f}`));
}
// tldts bundles the Public Suffix List (https://publicsuffix.org), under MPL 2.0: its text comes with DOMPurify.
add('Public Suffix List (in tldts)', 'MPL-2.0', ['node_modules/dompurify/LICENSE-MPL']);

// Rust: every crate compiled into the Android library (normal dependencies, not build scripts or proc macros).
const meta = JSON.parse(execFileSync('cargo', ['metadata', '--format-version', '1', '--filter-platform', 'aarch64-linux-android'],
  { cwd: 'src-tauri', maxBuffer: 1 << 28, encoding: 'utf8' }));
const packages = new Map(meta.packages.map((p) => [p.id, p]));
const nodes = new Map(meta.resolve.nodes.map((n) => [n.id, n]));
const shipped = new Set();
const todo = [meta.resolve.root];
while (todo.length) {
  for (const dep of nodes.get(todo.pop()).deps) {
    const p = packages.get(dep.pkg);
    if (shipped.has(p) || !dep.dep_kinds.some((k) => k.kind === null) || p.targets.every((t) => t.kind.includes('proc-macro'))) continue;
    shipped.add(p);
    todo.push(dep.pkg);
  }
}
const licenceFiles = (p) => {
  const dir = dirname(p.manifest_path);
  return readdirSync(dir).filter((f) => /^(LICEN[CS]E|COPYING|UNLICENSE|NOTICE)/i.test(f)).sort().map((f) => join(dir, f));
};
// A few crates publish no licence file: they get the standard text of their licence, from a crate that has it.
const textOf = (name) => licenceFiles([...shipped].find((p) => p.name === name))[0];
const standard = { 'Apache-2.0': join(dirname([...shipped].find((p) => p.name === 'tauri').manifest_path), 'LICENSE-APACHE-2.0'),
  'MPL-2.0': textOf('cssparser'), 'BSD-3-Clause': textOf('alloc-no-stdlib') };
for (const p of [...shipped].sort((a, b) => a.name.localeCompare(b.name))) {
  let files = licenceFiles(p);
  // seahash (via adblock) declares MIT but ships no licence file: the MIT text of jni, with seahash's authors.
  if (!files.length && p.license === 'MIT') {
    const mit = readFileSync(licenceFiles([...shipped].find((q) => q.name === 'jni')).find((f) => f.endsWith('LICENSE-MIT')), 'utf8');
    addText(`${p.name} ${p.version}`, p.license, mit.replace(/^Copyright .*$/m, `Copyright (c) ${p.authors.map((a) => a.replace(/ <.*>/, '')).join(', ')}`).trim());
    continue;
  }
  if (!files.length) {
    const spdx = Object.keys(standard).find((l) => p.license.includes(l));
    if (!spdx) throw new Error(`${p.name}: no licence file and no standard text for ${p.license}`);
    files = [standard[spdx]];
  }
  add(`${p.name} ${p.version}`, p.license, files);
}

// Android libraries, direct and indirect, as Gradle resolves them for the release build. Their POM (or a parent POM)
// declares the licence: all are Apache 2.0, whose text comes from the Tauri crate.
const android = 'src-tauri/gen/android';
const tree = execFileSync(join(process.cwd(), android, process.platform === 'win32' ? 'gradlew.bat' : 'gradlew'),
  ['-q', ':app:dependencies', '--configuration', 'arm64ReleaseRuntimeClasspath'], { cwd: android, encoding: 'utf8', shell: process.platform === 'win32' });
const cache = join(homedir(), '.gradle', 'caches', 'modules-2', 'files-2.1');
const pomOf = (group, artifact, version) => {
  const dir = join(cache, group, artifact, version);
  return existsSync(dir) && readdirSync(dir).map((h) => join(dir, h, `${artifact}-${version}.pom`)).find(existsSync);
};
const declared = (group, artifact, version) => {
  const pom = readFileSync(pomOf(group, artifact, version), 'utf8');
  const name = pom.match(/<license>\s*<name>([^<]+)<\/name>/)?.[1];
  if (name) return name;
  const parent = pom.match(/<parent>\s*<groupId>([^<]+)<\/groupId>\s*<artifactId>([^<]+)<\/artifactId>\s*<version>([^<]+)<\/version>/);
  if (!parent) throw new Error(`${group}:${artifact}: no licence in its POM`);
  return declared(parent[1], parent[2], parent[3]);
};
const libraries = new Set([...tree.matchAll(/--- ([\w.-]+):([\w.-]+):([\w.-]+)(?: -> ([\w.-]+))?/g)].map(([, g, a, v, to]) => `${g}:${a}:${to ?? v}`));
for (const coordinate of [...libraries].sort()) {
  const [group, artifact, version] = coordinate.split(':');
  const licence = declared(group, artifact, version);
  if (!/Apache.*2\.0/.test(licence)) throw new Error(`${coordinate}: unexpected licence ${licence}`);
  add(`${group}:${artifact} ${version}`, 'Apache-2.0', [standard['Apache-2.0']]);
}

// Filter lists for blocking trackers and ads (issue #191), shipped unmodified as separate files.
const lists = 'src-tauri/gen/android/app/src/main/assets/adblock';
add('EasyList, EasyPrivacy, EasyList Italy (The EasyList authors, https://easylist.to/)', 'GPL-3.0-or-later OR CC-BY-SA-3.0', [`${lists}/LICENSE-easylist`]);
add('uBlock Origin filters: uBlock filters, Privacy, Unbreak (https://github.com/uBlockOrigin/uAssets)', 'GPL-3.0', [`${lists}/ubo/LICENSE`]);

// Fonts (SIL Open Font License 1.1), with the files that come with them.
for (const [name, file] of [['Literata', 'OFL-Literata.txt'], ['Atkinson Hyperlegible Next', 'OFL-AtkinsonHyperlegibleNext.txt'], ['Atkinson Hyperlegible Mono', 'OFL-AtkinsonHyperlegibleMono.txt'], ['STIX Two Math', 'OFL-STIXTwoMath.txt']]) {
  add(name, 'OFL-1.1', [`src/assets/fonts/${file}`]);
}

writeFileSync(join(out, 'index.json'), JSON.stringify(entries, null, 1));
// The native About screen and the quote cards use Literata and Atkinson Hyperlegible Next: Android needs the TTF, not the woff2.
mkdirSync('src-tauri/gen/android/app/src/main/assets/fonts', { recursive: true });
for (const font of ['Literata.ttf', 'Literata-Italic.ttf', 'AtkinsonHyperlegibleNext.ttf']) {
  copyFileSync(`src/assets/fonts/${font}`, `src-tauri/gen/android/app/src/main/assets/fonts/${font}`);
}
console.log(`${entries.length} licences written to ${out}`);
