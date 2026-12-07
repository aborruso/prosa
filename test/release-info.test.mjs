import assert from 'node:assert/strict';
import { test } from 'node:test';
import { fill } from '../scripts/release-info.mjs';

const release = { tagName: 'v0.10.0', publishedAt: '2026-12-07T07:42:03Z', assets: [{ name: 'Prosa-0.10.0.apk', size: 13410572 }] };
const page = (lang) => `<html lang="${lang}"><p data-release-line hidden>Version <span data-release="version"></span>, `
  + `<span data-release="date"></span>, <span data-release="size"></span></p></html>`;

test('the release line is filled in the page language and shown', () => {
  assert.equal(fill(page('en'), release), '<html lang="en"><p data-release-line>Version <span data-release="version">0.10.0</span>, '
    + '<span data-release="date">December 7, 2026</span>, <span data-release="size">13.4 MB</span></p></html>');
  assert.match(fill(page('it'), release), /7 dicembre 2026<\/span>, <span data-release="size">13,4 MB/);
});

test('a release without an APK, or an unknown value, stops the publication', () => {
  assert.throws(() => fill(page('en'), { ...release, assets: [] }), /no \.apk/);
  assert.throws(() => fill('<html lang="en"><p data-release-line hidden><span data-release="colour"></span></p>', release), /left empty/);
});
