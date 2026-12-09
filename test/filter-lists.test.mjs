import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { existsSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { pathToFileURL } from 'node:url';

const script = resolve('scripts/filter-lists.mjs');

// Runs the script in an empty folder, with fetch answered locally: uAssets' filters.txt includes `include`.
function refresh(include) {
  const cwd = mkdtempSync(join(tmpdir(), 'filter-lists-'));
  const stub = join(cwd, 'stub.mjs');
  writeFileSync(stub, `
const filters = ${JSON.stringify(`! Title: uBlock filters\n!#include ${include}\n`)};
globalThis.fetch = async (url) => {
  const path = new URL(url).pathname;
  const body = path.endsWith('/commits/master') ? JSON.stringify({ sha: 'a'.repeat(40) })
    : path.endsWith('/filters/filters.txt') ? filters : '! Version: 1\\nmarker\\n';
  return { ok: true, status: 200, statusText: 'OK', text: async () => body, json: async () => JSON.parse(body) };
};`);
  const run = spawnSync(process.execPath, ['--import', pathToFileURL(stub).href, script], { cwd, encoding: 'utf8' });
  return { cwd, run };
}

test('anything but a bare .txt file name after !#include stops the refresh, writing nothing', () => {
  for (const include of ['p.txt#/../../../../../../../../../../escaped.txt', 'p.txt?/../../../../../../../../../../escaped.txt', '../escaped.txt', 'filters-2026.txt extra.txt']) {
    const { cwd, run } = refresh(include);
    try {
      assert.notEqual(run.status, 0, include);
      assert.match(run.stderr, /include/, include);
      assert.equal(existsSync(join(cwd, 'escaped.txt')), false, include);
      assert.equal(existsSync(join(cwd, 'src-tauri')), false, include);
    } finally {
      rmSync(cwd, { recursive: true, force: true });
    }
  }
});

test('a plain included name is downloaded and saved with the lists', () => {
  const { cwd, run } = refresh('filters-2026.txt');
  try {
    assert.equal(run.status, 0, run.stderr);
    assert.equal(existsSync(join(cwd, 'src-tauri/gen/android/app/src/main/assets/adblock/ubo/filters-2026.txt')), true);
  } finally {
    rmSync(cwd, { recursive: true, force: true });
  }
});
