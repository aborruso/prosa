// Copies the licence texts of the components shipped in the app into its assets, for the "Open source licences" screen.
// Texts are read from each component's own files: node_modules, the Cargo registry, the Gradle cache (POM) and the fonts folder.
import { copyFileSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync, existsSync } from 'node:fs';
import { homedir } from 'node:os';
import { join } from 'node:path';

const out = 'src-tauri/gen/android/app/src/main/assets/licenses';
rmSync(out, { recursive: true, force: true });
mkdirSync(out, { recursive: true });
const entries = [];
const add = (name, license, files) => {
  const file = `${entries.length}.txt`;
  writeFileSync(join(out, file), files.map((f) => readFileSync(f, 'utf8').trim()).join('\n\n----------\n\n'));
  entries.push({ name, license, file });
};

// JavaScript, in the reader view and the injected extraction script.
for (const pkg of ['@mozilla/readability', 'dompurify', 'tldts', 'tldts-core']) {
  const dir = `node_modules/${pkg}`;
  const { version, license } = JSON.parse(readFileSync(`${dir}/package.json`, 'utf8'));
  add(`${pkg} ${version}`, license, readdirSync(dir).filter((f) => /^LICEN[CS]E/i.test(f)).map((f) => `${dir}/${f}`));
}

// Rust: the Tauri runtime and its WebView layer, at the versions in Cargo.lock.
const lock = readFileSync('src-tauri/Cargo.lock', 'utf8');
const registry = join(process.env.CARGO_HOME ?? join(homedir(), '.cargo'), 'registry', 'src');
const index = readdirSync(registry).map((d) => join(registry, d));
for (const crate of ['tauri', 'wry']) {
  const version = lock.match(new RegExp(`name = "${crate}"\nversion = "([^"]+)"`))[1];
  const dir = index.map((d) => join(d, `${crate}-${version}`)).find(existsSync);
  const files = readdirSync(dir).filter((f) => /^LICENSE-(MIT|APACHE)/.test(f)).map((f) => join(dir, f));
  const license = readFileSync(join(dir, 'Cargo.toml'), 'utf8').match(/^license = "([^"]+)"/m)[1];
  add(`${crate} ${version}`, license, files);
}

// Android libraries: their POM declares the licence; the Apache 2.0 text comes from the Tauri crate above.
const apache = join(index.map((d) => join(d, `tauri-${lock.match(/name = "tauri"\nversion = "([^"]+)"/)[1]}`)).find(existsSync), 'LICENSE-APACHE-2.0');
const gradle = readFileSync('src-tauri/gen/android/app/build.gradle.kts', 'utf8');
const cache = join(homedir(), '.gradle', 'caches', 'modules-2', 'files-2.1');
for (const [, group, artifact, version] of gradle.matchAll(/implementation\("([^:"]+):([^:"]+):([^"]+)"\)/g)) {
  const dir = join(cache, group, artifact, version);
  const pom = readdirSync(dir).map((h) => join(dir, h, `${artifact}-${version}.pom`)).find(existsSync);
  const declared = readFileSync(pom, 'utf8').match(/<license>\s*<name>([^<]+)<\/name>/)[1];
  if (!/Apache.*2\.0/.test(declared)) throw new Error(`${group}:${artifact}: unexpected licence ${declared}`);
  add(`${group}:${artifact} ${version}`, 'Apache-2.0', [apache]);
}

// Fonts (SIL Open Font License 1.1), with the files that come with them.
for (const [name, file] of [['Literata', 'OFL-Literata.txt'], ['Atkinson Hyperlegible Next', 'OFL-AtkinsonHyperlegibleNext.txt'], ['Atkinson Hyperlegible Mono', 'OFL-AtkinsonHyperlegibleMono.txt']]) {
  add(name, 'OFL-1.1', [`src/assets/fonts/${file}`]);
}

writeFileSync(join(out, 'index.json'), JSON.stringify(entries, null, 1));
// The native About screen and the quote cards use Literata and Atkinson Hyperlegible Next: Android needs the TTF, not the woff2.
mkdirSync('src-tauri/gen/android/app/src/main/assets/fonts', { recursive: true });
for (const font of ['Literata.ttf', 'Literata-Italic.ttf', 'AtkinsonHyperlegibleNext.ttf']) {
  copyFileSync(`src/assets/fonts/${font}`, `src-tauri/gen/android/app/src/main/assets/fonts/${font}`);
}
console.log(`${entries.length} licences written to ${out}`);
