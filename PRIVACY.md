# Privacy

Prosa is an Android browser that shows web pages in reading mode. It has no account, no advertising, no usage statistics and no server of its own: whoever develops it receives no data from the people who use it.

## What stays on your phone

- **History**: title, address and time of the pages you open. Entries older than 90 days delete themselves; you can remove them one by one or all at once from the History menu.
- **Preferences**: text size and typeface, theme, whether images are shown in reading mode, the view you choose for each site (reading view or original page), the sites where you allowed ads, your answer to each site that asked for your location, and the format and theme of the last quote card, and the folder where *Save as Markdown* writes.
- **Quote cards**: the ones you save go to Pictures › Prosa; the ones you share go through a temporary copy, deleted after 24 hours.
- **Saved articles**: *Save as Markdown* writes the article as a Markdown file in the folder you choose with Android's folder picker. Prosa can write only in that folder, and you can change it after any save.
- **Site data**: like any browser, Android's WebView keeps cookies, cache and data of the sites you visit.

History, preferences and site data do not go into Google's backup of your phone, nor to a new phone when you move your apps there: a new phone, or Prosa installed again, starts empty. Quote cards and articles you save are ordinary files in Pictures › Prosa and in the folder you chose: they follow the backup or sync settings of those places.

Articles are extracted on the phone, with Mozilla's [Readability](https://github.com/mozilla/readability): the text of the pages is not sent to any outside service.

## Trackers and ads

On every page it loads, in reading mode and on the original page, Prosa blocks the requests a page makes to trackers and, unless you allowed them for that site, to ads. Each request is checked on the phone against filter lists that ship inside the app (EasyList, EasyPrivacy, EasyList Italy and uBlock Origin's lists); they change only with new versions of the app, and Prosa contacts no one to get them or to check a request. Requests wait for the lists to load; should they fail to load, or take more than five seconds, Prosa lets requests through unchecked rather than leave pages blank.

## Images in reading mode

By default the reading view downloads nothing from the network. If you turn on images (off by default), it downloads the article's images from the addresses the page gives, and the image the page declares for sharing (Open Graph). Before that, Prosa checks each address against the same filter lists and leaves out tiny images that only count visits. These requests are checked by address, not one by one as on the original page: an image that redirects elsewhere is not checked again. The images are sent without the article's address (no `Referer`).

## What leaves your phone

- **The sites you open** receive the browser's requests, as with any other browser, and can use their own tracking tools on the original page, beyond what the filter lists block.
- **Searches** typed in the address bar, and text you select and search with *Web search*, go to [DuckDuckGo](https://duckduckgo.com/privacy).
- **Check for updates**: only when you tap its button, in *About Prosa*, Prosa asks GitHub for its latest version, and GitHub sees your phone's address. If you then download the new version, the file comes from GitHub too. Prosa never checks by itself.
- **Google Safe Browsing**: Android's WebView keeps it on and Prosa does not turn it off. It checks addresses against a list of dangerous sites.
- **Sharing**: when you share a page or a quote card, the app and the people you choose receive it.

## Permissions

Prosa asks for Internet access, to load pages, and to know whether the phone is connected, to load again a page that did not load when the connection comes back. Saving articles needs no permission: Android's folder picker gives Prosa access to the one folder you choose. It asks Android for the location only when a site asks for it and you allow that site: the location then goes to that site, as in any browser.

## Contact

For questions, [open an issue](https://github.com/ondata/prosa/issues).
