---
type: Playbook
title: Before and after
description: Check that a change to the extraction helps the page it is for and does not hurt the others, with scripts/compare.mjs.
resource: ../scripts/compare.mjs
tags: [testing, extraction]
timestamp: 2026-12-12
---

# Why

A rule that fixes one site can take text away from another. The unit tests and the [hard sites](hard-sites.md) say whether a page is read; they do not say whether its text changed. Before a pull request that changes the extraction, compare what `main` and the branch extract from the same pages.

# Method

[`scripts/compare.mjs`](../scripts/compare.mjs) opens each page once in headless Chrome at phone size, waits for it to settle, then runs both builds of the extraction script on that **same load**. Two loads of the same page can differ (ads, metering, scripts that run late): comparing on one load keeps that out.

```bash
# on main
npx vite build --config vite.extract.config.ts
cp src-tauri/gen/android/app/src/main/assets/extract.js /tmp/before.js
# on the branch
npx vite build --config vite.extract.config.ts
cp src-tauri/gen/android/app/src/main/assets/extract.js /tmp/after.js

npm run compare -- /tmp/before.js /tmp/after.js pages.txt
```

`pages.txt` has one URL per line (lines starting with `#` are skipped); without it, the pages of `test/sites.json`. Six pages load at once, each in its own tab, so fifty pages take about two minutes; the extraction times run higher than with one page alone, and are meant for comparing before and after. `TABS=12` loads twelve at once and finishes about a third sooner (98 pages: 118 s against 178), but the times are less exact, since the tabs share the processor; to measure a slowdown, keep six or fewer. For each page the script prints `same` or `DIFF`, the length of the text and the time the extraction took; for each page that changed, the first words before and after, and two files with the texts, one paragraph per line.

Then:

1. Diff the two texts of every page that changed and decide whether each change is a gain, a loss or noise. A page that differs only in one run, and not when compared again on its own, changed between loads.
2. Write the result in the pull request: how many pages, which changed and how, the slowest extraction.

# Pages

About fifty: the URLs in `test/sites.json`, a few articles from each of a dozen papers in Italian, English and German (some with paywalls), the pages reported in the issues, and Wikipedia in two languages.

# Limits

- A desktop browser is not the phone: confirm on the phone the page the change is for (see [Testing on a phone](phone-testing.md)).
- Pages behind a consent wall are compared before the answer, so they say nothing about the article: answer the wall by hand for the ones that matter.
