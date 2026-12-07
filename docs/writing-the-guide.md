---
type: Playbook
title: Writing the guide
description: The choices behind the user guide and the site's pages - who they speak to, words, facts, screenshots, accessibility.
tags: [site, guide, writing, accessibility]
timestamp: 2026-12-07
---

# Who it is for

The guide and the site speak to people who read on their phone, not to developers. Plain words, short sentences, what changes for them. Technical details go in these notes, in the issues or, for releases, in the "Technical notes" at the end ([Workflow](/workflow.md)).

# Two languages, same content

- Every page exists in English (`site/`) and Italian (`site/it/`), with the same sections in the same order. Each links to the other (`hreflang`, the language link in the header).
- Each language uses the words that context really uses, not a literal translation or an invented metaphor. For Android settings and technical terms, check how Android and the official documentation say it in that language (for example "certificato di firma", not "sigillo"). A term that Italian usually keeps in English (screenshot, browser, link) stays in English. The same goes for specialist vocabulary: in typography, spurs are "speroni" and counters "controforme", not "grazie" (which are serifs).

# Structure

- **One task per section** in the guide, with its own `id` and an entry in the table of contents.
- **Exact names** of buttons and settings, in bold, as they appear on screen.
- Every page has the same header: **Prosa** (the home page), the main pages (Guide, Readability, Install, Why) and the other language. The current page has `aria-current="page"`. A new main page goes in the header of every page, in both languages, and must still fit on one row at 320 px.
- The guide says how to do things. [Readability](../site/readability.html) says what Prosa does for reading and why, one numbered section per feature: a new feature for reading gets a new section, and the count in the intro changes with it. The two link to each other.

# Facts

- Every statement about Prosa is checked in the code before it is written: values (sizes, times, thresholds), defaults, which view a feature works in. If something cannot be checked, it is left out.
- Statements about others (typefaces, studies, other browsers) come from primary sources, listed as numbered **Sources** at the end of the page, with links. Name the version Prosa actually ships (for example Atkinson Hyperlegible Next, not the 2019 original).

# Screenshots

- Public pages only, the same ones each time: see *Pages for screenshots* in [Testing on a phone](/phone-testing.md).
- A comparison with another browser uses the same page in both, captured in the same state (for example while scrolling, when a scrollbar shows).
- Cropped without the status bar (1080×2271 on the reference phone), saved as WebP at 360 and 720 px wide (`site/img/<name>-360.webp`, `-720.webp`), shown with `srcset` inside `.shots wide`.
- Pictures of Prosa are retaken only when the screen they show changes ([Workflow](/workflow.md)). Android's own settings are in Italian on the reference phone: the English guide says so once, and gives the Italian names.
- Alt text says what the picture shows, including what matters in it (a selected option, a mark on the edge); the caption is one short line.

# Accessibility

Every page meets WCAG 2.2 level AA: see the checklist under *Rules* in [Workflow](/workflow.md). The colours and type come from [DESIGN.md](../DESIGN.md).

# When it changes

A pull request that changes what the guide describes updates it in both languages and says "Guide: updated" or "Guide: unchanged" ([Workflow](/workflow.md)).
