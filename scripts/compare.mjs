// Compares two builds of the extraction script on the same pages: for each page, one load in headless Chrome at
// phone size, then both scripts on that same load. Prints the pages whose text changed and saves both texts, one
// paragraph per line, for a closer look. Live sites change: run it by hand, not in CI. See docs/before-after.md.
//
//   node scripts/compare.mjs <before extract.js> <after extract.js> [file with one URL per line]
//
// Without a file, the pages of test/sites.json.
import { spawn } from 'node:child_process';
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';

const [beforeFile, afterFile, urlFile] = process.argv.slice(2);
if (!beforeFile || !afterFile) {
  console.error('Usage: node scripts/compare.mjs <before extract.js> <after extract.js> [file with one URL per line]');
  process.exit(2);
}
const CHROME = process.env.CHROME ?? 'C:/Program Files/Google/Chrome/Application/chrome.exe';
// Several pages at once, each in its own tab and still compared on its own load; printed in the list's order.
// More tabs finish sooner (TABS=12: a third less time), but they share the processor: the extraction times are less exact.
const TABS = Number(process.env.TABS ?? 6);
if (!Number.isInteger(TABS) || TABS < 1) {
  console.error(`TABS must be a whole number, 1 or more: ${process.env.TABS}`);
  process.exit(2);
}
const UA = 'Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36';
const urls = urlFile
  ? readFileSync(urlFile, 'utf8').split(/\r?\n/).map((line) => line.trim()).filter((line) => line && !line.startsWith('#'))
  : JSON.parse(readFileSync(new URL('../test/sites.json', import.meta.url), 'utf8')).map((site) => site.url);

// The extracted text, one paragraph per line, and the time the extraction took; null when nothing is read.
const probe = (bundle) => `(function(){${bundle}
const start = performance.now();
const article = LetturaExtract.extract();
const ms = Math.round(performance.now() - start);
if (!article || typeof article !== 'object') return { text: null, ms };
// An AMP page: the app reads the regular page instead (issue #283), a result of its own, not lost text.
if (article.canonical) return { text: 'canonical: ' + article.canonical, ms };
const box = document.createElement('div');
box.innerHTML = article.content;
const text = [...box.querySelectorAll('h1, h2, h3, h4, p, li, blockquote, figcaption, td, pre')]
  .filter((block) => !block.querySelector('p, li'))
  .map((block) => block.textContent.replace(/\\s+/g, ' ').trim()).filter(Boolean).join('\\n');
return { text, ms };
})()`;
const versions = { before: probe(readFileSync(beforeFile, 'utf8')), after: probe(readFileSync(afterFile, 'utf8')) };

const profile = mkdtempSync(join(tmpdir(), 'prosa-compare-'));
const chrome = spawn(CHROME, ['--headless=new', '--remote-debugging-port=0', `--user-data-dir=${profile}`, '--no-first-run', 'about:blank']);
const port = await new Promise((resolve) => chrome.stderr.on('data', (d) => {
  const m = /ws:\/\/[^:]+:(\d+)\//.exec(d.toString());
  if (m) resolve(m[1]);
}));
const { webSocketDebuggerUrl } = await (await fetch(`http://127.0.0.1:${port}/json/version`)).json();
const ws = new WebSocket(webSocketDebuggerUrl);
await new Promise((resolve) => ws.addEventListener('open', resolve));

let next = 0;
const pending = new Map();
const listeners = new Set();
ws.addEventListener('message', ({ data }) => {
  const msg = JSON.parse(data);
  if (msg.id) pending.get(msg.id)?.(msg);
  else listeners.forEach((listen) => listen(msg));
});
const send = (method, params = {}, sessionId) => new Promise((resolve, reject) => {
  const id = ++next;
  pending.set(id, (msg) => (msg.error ? reject(new Error(msg.error.message)) : resolve(msg.result)));
  ws.send(JSON.stringify({ id, method, params, sessionId }));
});
const loaded = (sessionId) => new Promise((resolve) => {
  const listen = (msg) => {
    if (msg.sessionId === sessionId && msg.method === 'Page.loadEventFired') { listeners.delete(listen); resolve(); }
  };
  listeners.add(listen);
});

async function compare(url) {
  const { targetId } = await send('Target.createTarget', { url: 'about:blank' });
  const { sessionId } = await send('Target.attachToTarget', { targetId, flatten: true });
  try {
    await send('Page.enable', {}, sessionId);
    await send('Emulation.setUserAgentOverride', { userAgent: UA }, sessionId);
    await send('Emulation.setDeviceMetricsOverride', { width: 412, height: 915, deviceScaleFactor: 2.6, mobile: true }, sessionId);
    const load = loaded(sessionId);
    await send('Page.navigate', { url }, sessionId);
    await Promise.race([load, sleep(20_000)]);
    await sleep(8_000); // pages that reload themselves, and scripts that run late
    const result = {};
    for (const [name, expression] of Object.entries(versions)) {
      const { result: value } = await send('Runtime.evaluate', { expression, returnByValue: true }, sessionId);
      result[name] = value.value ?? { text: `error: ${value.description}`, ms: 0 };
    }
    return result;
  } catch (e) {
    return { before: { text: `error: ${e.message}`, ms: 0 }, after: { text: `error: ${e.message}`, ms: 0 } };
  } finally {
    await send('Target.closeTarget', { targetId });
  }
}

const out = join(tmpdir(), `prosa-compare-${Date.now()}`);
mkdirSync(out);
const size = (text) => (text === null ? 'none' : String(text.length));
const start = (text) => (text === null ? '' : JSON.stringify(text.replace(/\n/g, ' ').slice(0, 60)));
let changed = 0;
let slowest = 0;
const results = [];
let taken = 0;
await Promise.all(Array.from({ length: TABS }, async () => {
  while (taken < urls.length) {
    const index = taken++;
    results[index] = await compare(urls[index]);
  }
}));
for (const [index, url] of urls.entries()) {
  const { before, after } = results[index];
  slowest = Math.max(slowest, after.ms);
  if (before.text === after.text) {
    console.log(`same  ${size(after.text).padStart(6)}  ${String(after.ms).padStart(4)} ms  ${url}`);
    continue;
  }
  changed++;
  const name = String(index + 1).padStart(2, '0');
  writeFileSync(join(out, `${name}-before.txt`), `${url}\n\n${before.text ?? ''}\n`);
  writeFileSync(join(out, `${name}-after.txt`), `${url}\n\n${after.text ?? ''}\n`);
  console.log(`DIFF  ${size(before.text).padStart(6)} -> ${size(after.text)}  ${String(after.ms).padStart(4)} ms  ${url}`);
  console.log(`      before ${start(before.text)}\n      after  ${start(after.text)}\n      texts  ${join(out, `${name}-*.txt`)}`);
}
console.log(`\n${changed} of ${urls.length} pages changed; slowest extraction after: ${slowest} ms; texts in ${out}`);

ws.close();
chrome.kill();
await sleep(500);
rmSync(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
