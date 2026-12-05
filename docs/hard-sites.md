---
type: Reference
title: Hard sites
description: Pages that once fooled the reading view, checked live in headless Chrome.
resource: ../test/sites.json
tags: [testing, extraction, consent, paywall]
timestamp: 2026-12-05
---

# What it is

[`test/sites.json`](../test/sites.json) lists pages that once fooled Prosa, with what Prosa should do with each and why. [`scripts/sites.mjs`](../scripts/sites.mjs) opens each one in headless Chrome with an Android user agent, runs the app's own extraction script on it and compares.

Only permalinks are kept, never copies of the articles.

# Fixes are general, not per site

A hard site is fixed by recognising the *behaviour* that fooled Prosa, so the fix holds for every site that behaves the same way: a check page that reloads itself (hdblog, issue #1), a consent banner with more text than the article (repubblica), the WebView reporting a page as finished before its document is there (kdnuggets, issue #51). The site goes into `test/sites.json`, which is the catalogue of the cases; the fix goes into the shared code. The only lists of known names are in `src/reader.ts`: `CONSENT_SELECTOR`, the consent managers' boxes, and `AUDIO_PLAYER_SELECTOR`, the text-to-speech players that sites put inside the article (BeyondWords on foxnews.com, issue #55). Both are vendors' widgets, found on many sites, not rules for one site.

No per-site rules for now: they break when the site changes and do not help the next site with the same problem. If a case ever needs one (an article selector, an element to drop), it becomes declarative data in a folder of its own, one file per domain, not code: [`ftr-site-config`](https://github.com/fivefilters/ftr-site-config) (FiveFilters, used by Wallabag) is a tested format to start from. That folder is decided when the first such case arrives.

# Schema

| Field    | Meaning |
|----------|---------|
| `url`    | The page. |
| `expect` | `reader` (the article is shown in reading view), `not-article`, `consent-wall` (an "accept or subscribe" choice the person must make on the original page) or `paywall`. |
| `why`    | What made the page hard, with the issue if there is one. |

# Examples

```bash
npm run build   # also builds the extraction script the check injects
npm run sites
```

Each line says `ok` or `FAIL`, the expected and the actual result, and the page.

# Limits

- Live sites change, and some block robots: run it by hand, not in CI.
- Headless Chrome starts with a fresh profile and no consent given, so it meets consent banners that a phone may no longer show. A `FAIL` here is a lead to check on a phone, not a verdict.
