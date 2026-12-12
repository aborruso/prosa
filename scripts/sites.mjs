// Opens each page of test/sites.json in headless Chrome, runs the app's extraction script on it,
// and compares what Prosa would do with what is expected. Live sites change and some block robots:
// run it by hand (npm run sites, after npm run build), not in CI.
import { spawn } from 'node:child_process';
import { mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';

const CHROME = process.env.CHROME ?? 'C:/Program Files/Google/Chrome/Application/chrome.exe';
// Several pages at once, each in its own tab; printed in the list's order. TABS=1 for one at a time.
const TABS = Number(process.env.TABS ?? 6);
if (!Number.isInteger(TABS) || TABS < 1) {
  console.error(`TABS must be a whole number, 1 or more: ${process.env.TABS}`);
  process.exit(2);
}
const UA = 'Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36';
const sites = JSON.parse(readFileSync(new URL('../test/sites.json', import.meta.url), 'utf8'));
const bundle = readFileSync(new URL('../src-tauri/gen/android/app/src/main/assets/extract.js', import.meta.url), 'utf8');

// What the app does with the page: reading, or the original page and the reason why.
const probe = `(function(){${bundle}
const article = LetturaExtract.extract();
if (article?.canonical) return 'canonical';
if (article && !LetturaExtract.wall()) return 'reader:' + article.content.replace(/<[^>]+>/g, '').length;
if (LetturaExtract.wall()) return 'consent-wall';
return LetturaExtract.paywall() ? 'paywall' : 'not-article';
})()`;

const profile = mkdtempSync(join(tmpdir(), 'prosa-sites-'));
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

async function check(url) {
  const { targetId } = await send('Target.createTarget', { url: 'about:blank' });
  const { sessionId } = await send('Target.attachToTarget', { targetId, flatten: true });
  try {
    await send('Page.enable', {}, sessionId);
    await send('Emulation.setUserAgentOverride', { userAgent: UA }, sessionId);
    await send('Emulation.setDeviceMetricsOverride', { width: 412, height: 915, deviceScaleFactor: 2.6, mobile: true }, sessionId);
    const load = loaded(sessionId);
    await send('Page.navigate', { url }, sessionId);
    await Promise.race([load, sleep(20_000)]);
    // Pages that reload themselves, and consent walls added late (Sourcepoint), need a few more seconds.
    await sleep(8_000);
    const { result } = await send('Runtime.evaluate', { expression: probe, returnByValue: true }, sessionId);
    return result.value ?? `error: ${result.description}`;
  } catch (e) {
    return `error: ${e.message}`;
  } finally {
    await send('Target.closeTarget', { targetId });
  }
}

const results = [];
let taken = 0;
await Promise.all(Array.from({ length: TABS }, async () => {
  while (taken < sites.length) {
    const index = taken++;
    results[index] = await check(sites[index].url);
  }
}));
let failures = 0;
for (const [index, site] of sites.entries()) {
  const got = results[index];
  const ok = got.split(':')[0] === site.expect;
  if (!ok) failures++;
  console.log(`${ok ? 'ok  ' : 'FAIL'} ${site.expect.padEnd(12)} ${got.padEnd(16)} ${site.url}`);
}
console.log(`\n${sites.length - failures}/${sites.length} as expected`);

ws.close();
chrome.kill();
await sleep(500);
rmSync(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
process.exit(failures ? 1 : 0);
