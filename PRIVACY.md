# Privacy

Prosa is an Android browser that shows web pages in reading mode. It has no account, no advertising, no usage statistics and no server of its own: whoever develops it receives no data from the people who use it.

## What stays on your phone

- **History**: title, address and time of the pages you open. Entries older than 90 days delete themselves; you can remove them one by one or all at once from the History menu.
- **Preferences**: text size and typeface, theme, the view you choose for each site (reading view or original page), your answer to each site that asked for your location, and the format and theme of the last quote card.
- **Quote cards**: the ones you save go to Pictures › Prosa; the ones you share go through a temporary copy, deleted after 24 hours.
- **Site data**: like any browser, Android's WebView keeps cookies, cache and data of the sites you visit.

Articles are extracted on the phone, with Mozilla's [Readability](https://github.com/mozilla/readability): the text of the pages is not sent to any outside service.

## What leaves your phone

- **The sites you open** receive the browser's requests, as with any other browser, and can use their own tracking tools on the original page.
- **Searches** typed in the address bar go to [DuckDuckGo](https://duckduckgo.com/privacy).
- **Google Safe Browsing**: Android's WebView keeps it on and Prosa does not turn it off. It checks addresses against a list of dangerous sites.
- **Android backup**: if Google backup is on for your phone, Prosa's history and preferences may be included in it, like the data of other apps.
- **Sharing**: when you share a page or a quote card, the app and the people you choose receive it.

## Permissions

Prosa asks for Internet access, to load pages, and to know whether the phone is connected, to load again a page that did not load when the connection comes back. It asks Android for the location only when a site asks for it and you allow that site: the location then goes to that site, as in any browser.

## Contact

For questions, [open an issue](https://github.com/aborruso/prosa/issues).
