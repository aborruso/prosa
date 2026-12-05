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
