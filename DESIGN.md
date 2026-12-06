---
version: alpha
name: Prosa
description: A quiet, typographic design system for a reading browser on Android. Warm paper and ink neutrals, one teal accent, Literata for reading and Atkinson Hyperlegible for everything around it.
---

# Prosa

The design system of Prosa, an Android browser that opens every page in reading mode. This file follows the [DESIGN.md format](https://github.com/google-labs-code/design.md). The screen-by-screen implementation spec, with sizes, states and acceptance criteria, is in [design/SPEC.md](design/SPEC.md); the app icon is in [design/icona/](design/icona/).

## Overview

Prosa exists to get out of the way. Its personality is that of a well-made book: calm, warm and precise, never decorative for its own sake. The reader should feel that the page has been *set* for them, with generous margins, a comfortable line length and type made for long reading on screens.

- **Text first.** The article is the interface. Chrome (the address bar, the buttons) is small, quiet and at the bottom of the screen, where the thumb is.
- **One accent.** A single teal marks what is active or important: the reading button when reading mode is on, the quotation mark of the brand, the progress line. Nothing else competes with it.
- **Paper and ink.** Neutrals are warm, not grey: off-white paper and near-black ink in light mode, soft charcoal and warm off-white in dark mode. Light and dark are equals; the app follows the system theme unless the reader chooses otherwise.
- **Accessible by default.** Every text colour meets WCAG AA on its background, every touch target is at least 48dp, every control has a spoken label, and the reader can switch to Atkinson Hyperlegible, a typeface designed for people with low vision.
- **The quotation mark is the brand.** Literata's opening quotation mark “ is the logo, the wordmark's lead-in, the marker of quotes in articles and the opening of every quote card.

## Colors

The palette is two mirrored sets of warm neutrals with one accent each. Token names without a suffix are the light theme; `-dark` tokens are the dark theme. Native Android screens use the same values under the names in `res/values/colors.xml` and `res/values-night/colors.xml`.

- **Prosa Teal (#1E6A61, dark #8FD0C5):** the accent. Active reading button, links, the brand quotation mark, focus rings, the progress line, primary buttons. Also the background of the app icon.
- **Ink (#22201C, dark #E7E4DD):** body text and headings. 15.3:1 on paper (14.5:1 in dark).
- **Paper (#FAF8F4, dark #141417):** the reading background, warmer and softer than pure white or black.
- **Graphite (#3D3A34, dark #CFCBC2):** quotations and the tagline, one step softer than ink.
- **Stone (#6B665D, dark #A29E95):** secondary text, metadata, the path in the address, secondary icons. 5.4:1 on paper (6.9:1 in dark).
- **Linen (#F1EEE7, dark #26262C):** the "pill" surface: address field, chips, code blocks, secondary buttons.
- **Sand (#E2DDD3, dark #2C2C33):** hairlines and borders.
- **Bar (#FFFFFF, dark #1B1B20):** the bottom bar and the menu sheet, lifted slightly above the paper.
- **On teal (#FFFFFF, dark #0E2B27):** icons and text on the accent. 6.4:1 (8.6:1 in dark).

```yaml
colors:
  primary: "#1E6A61"
  primary-dark: "#8FD0C5"
  on-primary: "#FFFFFF"
  on-primary-dark: "#0E2B27"
  neutral: "#FAF8F4"
  neutral-dark: "#141417"
  on-surface: "#22201C"
  on-surface-dark: "#E7E4DD"
  quote: "#3D3A34"
  quote-dark: "#CFCBC2"
  secondary: "#6B665D"
  secondary-dark: "#A29E95"
  surface: "#FFFFFF"
  surface-dark: "#1B1B20"
  surface-container: "#F1EEE7"
  surface-container-dark: "#26262C"
  outline: "#E2DDD3"
  outline-dark: "#2C2C33"
  card-dark-background: "#141417"
  card-dark-text: "#E7E4DD"
  card-dark-mark: "#8FD0C5"
  card-dark-muted: "#A29E95"
  card-light-background: "#FAF8F4"
  card-light-text: "#22201C"
  card-light-mark: "#1E6A61"
  card-light-muted: "#6B665D"
  card-accent-background: "#1E6A61"
  card-accent-text: "#FFFFFF"
  card-accent-mark: "#8FD0C5"
  card-accent-muted: "#CFE9E4"
```

## Typography

Three families from two type designs, all under the SIL Open Font License and bundled with the app.

- **Literata** (variable, with optical sizes) is the reading face: article text, headings, quotations, the wordmark and quote cards. Designed for long reading on screens, it keeps its warmth at small sizes and gains contrast at large ones.
- **Atkinson Hyperlegible Next** is the interface face: metadata, captions, tables, menus, buttons and labels. Its letters are designed to be told apart (I, l and 1; O and 0), which makes it the alternative reading face too: the reader can set the whole article in it from the Text appearance menu.
- **Atkinson Hyperlegible Mono** sets code.

Reading text starts at 19px with a 1.6 line height, on a column of at most 38rem, about 66 characters per line. The reader can change the size from 16 to 24px; headings and metadata scale with it. Headings stay modest, close to the body size, so the article reads as prose and not as a poster.

```yaml
typography:
  wordmark:
    fontFamily: Literata
    fontSize: 64px
    fontWeight: 600
    lineHeight: 1
    letterSpacing: -0.02em
  tagline:
    fontFamily: Literata Italic
    fontSize: 20px
    fontWeight: 400
  headline-lg:
    fontFamily: Literata
    fontSize: 1.5rem
    fontWeight: 700
    lineHeight: 1.18
    letterSpacing: -0.01em
  headline-md:
    fontFamily: Literata
    fontSize: 1.25rem
    fontWeight: 650
    lineHeight: 1.25
  headline-sm:
    fontFamily: Literata
    fontSize: 1.1rem
    fontWeight: 650
    lineHeight: 1.3
  body-lg:
    fontFamily: Literata
    fontSize: 1.1875rem
    fontWeight: 400
    lineHeight: 1.6
  body-lg-hyperlegible:
    fontFamily: Atkinson Hyperlegible Next
    fontSize: 1.1875rem
    fontWeight: 400
    lineHeight: 1.6
  quote:
    fontFamily: Literata Italic
    fontSize: 1.05em
    fontWeight: 400
    lineHeight: 1.5
  code:
    fontFamily: Atkinson Hyperlegible Mono
    fontSize: 0.8em
    lineHeight: 1.55
  label-lg:
    fontFamily: Atkinson Hyperlegible Next
    fontSize: 16px
    fontWeight: 400
  label-md:
    fontFamily: Atkinson Hyperlegible Next
    fontSize: 15px
    fontWeight: 400
    lineHeight: 1.5
  label-sm:
    fontFamily: Atkinson Hyperlegible Next
    fontSize: 14px
    fontWeight: 400
  card-quote:
    fontFamily: Literata Italic
    fontSize: 64px
    fontWeight: 400
    lineHeight: 1.32
    fontVariation: "'opsz' 72"
  card-title:
    fontFamily: Atkinson Hyperlegible Next
    fontSize: 34px
    fontWeight: 600
    lineHeight: 1.2
  card-domain:
    fontFamily: Atkinson Hyperlegible Next
    fontSize: 30px
    fontWeight: 400
    lineHeight: 1
```

Native screens express `label-*` sizes in sp, so they follow the system font size. On quote cards, the quote shrinks 4px at a time, down to 40px, until it fits; if it still does not fit, the card grows taller rather than cut the words.

## Layout

The reading view is a single centred column: at most 38rem wide, with side margins on narrow screens. Everything the hand needs lives in one bar at the bottom of the screen, above the system navigation: the address field, the reading button and the menu. Menus open as bottom sheets from the same edge, so the thumb never has to reach the top.

Spacing follows a 4dp rhythm. Touch targets are at least 48dp, list rows 52 to 64dp. Quote cards are drawn at 1080px wide in three formats: square (1080×1080), post 4:5 (1080×1350) and story (1080×1920, with the quote centred to leave room for the story apps' controls).

```yaml
spacing:
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 24px
  xxl: 32px
  reading-column: 38rem
  touch-target: 48px
  bar-padding-x: 12px
  bar-padding-y: 10px
  sheet-padding-x: 20px
  menu-row: 56px
  card-width: 1080px
  card-square-margin: 96px
  card-post-margin: 104px
  card-story-margin-x: 120px
  card-story-margin-y: 260px
```

## Elevation & Depth

Prosa is flat. Hierarchy comes from tone, not shadow: the bar and the menu sheet sit on a surface slightly lighter (or, in dark mode, slightly lighter charcoal) than the paper, separated from the page by a 1dp hairline in the outline colour. The only shadow is a 4dp elevation on the floating "back to top" button, which has to read as above the text it floats over. When a sheet is open, the page behind it is dimmed.

## Shapes

Shapes are soft and round, to contrast with the sharp, typographic page. Controls that the finger touches are pills or circles: the address field, chips, the reading button, the theme swatches. Containers have generous rounded corners at the top (the menu sheet). Inside the article, corners stay small: code blocks and inline code are only slightly rounded, so they do not compete with the text.

```yaml
rounded:
  none: 0px
  sm: 4px
  md: 10px
  lg: 20px
  pill: 24px
  full: 9999px
```

## Components

The main building blocks of the interface. Sizes and states are detailed in [design/SPEC.md](design/SPEC.md).

- **Bottom bar:** address field (pill, lock icon, the domain in ink and the path in stone), reading button, menu button. A 2dp progress line in the accent runs along its top edge while reading.
- **Images button:** a 48dp button to the left of the reading button, with an image icon. Hidden images (the default): no background, icon with a diagonal line. Shown: solid teal circle, no line. One global preference, not per article.
- **Reading button:** a 48dp circle with an open-book icon. Solid teal when reading mode is on; outlined in teal on the original page; outlined in the border colour, with a stone icon, when the page cannot be read.
- **Menu sheet:** a bottom sheet with the current page at the top, then one action per row with a 24dp stone icon. Its second level, Text appearance, replaces the content of the same sheet instead of stacking a new one.
- **Chips:** segmented choices (size, typeface, theme, card format); the selected one is solid teal.
- **Quote card:** the brand quotation mark in the accent, the quote in Literata italic, then a short accent bar, the article title and its site. Three themes: dark, light and accent.

```yaml
components:
  bottom-bar:
    backgroundColor: "{colors.surface}"
    padding: 12px
  address-field:
    backgroundColor: "{colors.surface-container}"
    textColor: "{colors.on-surface}"
    typography: "{typography.label-lg}"
    rounded: "{rounded.pill}"
    height: 48px
  reading-button-active:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.full}"
    size: 48px
  reading-button-original:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.primary}"
    rounded: "{rounded.full}"
    size: 48px
  reading-button-unavailable:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.secondary}"
    rounded: "{rounded.full}"
    size: 48px
  menu-sheet:
    backgroundColor: "{colors.surface}"
    rounded: "{rounded.lg}"
    padding: 20px
  menu-row:
    textColor: "{colors.on-surface}"
    typography: "{typography.label-lg}"
    height: 56px
  chip:
    backgroundColor: "{colors.surface-container}"
    textColor: "{colors.on-surface}"
    rounded: "{rounded.full}"
    height: 48px
  chip-selected:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.full}"
    height: 48px
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.full}"
    height: 52px
  button-secondary:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.primary}"
    rounded: "{rounded.full}"
    height: 52px
  back-to-top:
    backgroundColor: "{colors.surface-container}"
    textColor: "{colors.on-surface}"
    rounded: "{rounded.full}"
    size: 48px
  code-block:
    backgroundColor: "{colors.surface-container}"
    typography: "{typography.code}"
    rounded: "{rounded.md}"
  quote-card-dark:
    backgroundColor: "{colors.card-dark-background}"
    textColor: "{colors.card-dark-text}"
    typography: "{typography.card-quote}"
  quote-card-light:
    backgroundColor: "{colors.card-light-background}"
    textColor: "{colors.card-light-text}"
    typography: "{typography.card-quote}"
  quote-card-accent:
    backgroundColor: "{colors.card-accent-background}"
    textColor: "{colors.card-accent-text}"
    typography: "{typography.card-quote}"
```

### Brand

- **Wordmark:** "“Prosa", in Literata 600 with the quotation mark in the accent and the word in ink. It is live text, not an image, so it follows the theme and screen readers read it.
- **App icon:** Literata's “ in white on Prosa Teal, from the real outline of the glyph. Files and variants are in [design/icona/](design/icona/), with an adaptive icon and a monochrome layer for themed icons.
- **Tagline:** *The web, for reading.* (*Il web, da leggere.*)

## Do's and Don'ts

- Do let the text lead: if a screen needs a new element, ask first whether it can be text.
- Do use the accent for one thing per screen: what is active, or the single main action.
- Do design every screen in light and dark, and check WCAG AA contrast (4.5:1 for text) in both.
- Do keep touch targets at least 48dp and give every icon-only control a spoken label.
- Do respect the system settings: font size, dark theme, and "remove animations" (then change state without animating).
- Don't use emoji or decorative illustrations in the interface; icons are simple strokes.
- Don't put controls at the top of the screen: the hand lives at the bottom.
- Don't add colours outside the palette, or a second accent.
- Don't crop or cut words in a quote card: it grows taller instead.
