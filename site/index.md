# Prosa

*The web, for reading.*

Every page opens with just its text. An Android browser, free and open source.

[Download for Android](https://github.com/aborruso/prosa/releases/latest) · [How to install it](install.html)

## The difference

The same news article, opened from the same link. In a normal browser the whole first screen is logo, menus, recommended videos and buttons: not one line of the article yet. In Prosa the text starts at once.

## The original page, one tap away

Prosa never takes the page away from you. One tap on the book icon shows the site as it was made; another brings the text back. From the menu you can also share the link or the whole text, or open the page in another browser. A site you read often can always open as text, or always as the original page.

[In the guide: reading mode and original page →](guide.html#reading-and-original)

## Reading appearance

Choose the size, the typeface and the theme. Literata is made for reading on screens; Atkinson Hyperlegible is designed for people with low vision. The theme follows your phone, or stays light or dark. If you want them, the article's images too: a button next to the book shows or hides them.

[In the guide: reading appearance →](guide.html#appearance)

## Quote cards

Select a sentence and turn it into an image, with the title and the site underneath: square, 4:5 for a post or tall for a story. Save it, send it to a chat or share it on social media. How: touch and hold the sentence to select it, then tap **Quote card** in the menu that appears, next to Copy and Share.

[In the guide: how to make a quote card →](guide.html#quote-cards)

## Why

If you opened a link to read it, the browser should show you something to read. That is why Prosa works best as your **default browser**: the links you tap in a chat, an email or another app open as text.

It also keeps a history on your phone, with search, that deletes entries older than 90 days by itself. Select some text and you can search it with DuckDuckGo without leaving Prosa. And Prosa reads only what a site already shows to everyone: it never gets around a paywall or a login.

[Why I made Prosa →](why.html)

## How it is built

Prosa is an Android app made with Tauri. The page you open loads in a normal Android web view; Readability, the same library behind Firefox's Reader View, finds the article in it, and a second view shows the article alone, in Literata or Atkinson Hyperlegible. History, settings and quote cards are native Android code. Trackers and ads are blocked with adblock-rust, by Brave, and the EasyList and uBlock Origin lists.

Its [source code](https://github.com/aborruso/prosa) is free and open, under the MIT licence. The components are described in [How it is built](https://github.com/aborruso/prosa#how-it-is-built), in the README.

## Privacy

No account, no advertising, no usage statistics, no server of its own: whoever develops Prosa receives no data from the people who use it. Trackers are blocked on every page you open, and ads too, unless you allow them for a site you want to support. Your history and settings stay on your phone. The details are in the [privacy notes](https://github.com/aborruso/prosa/blob/main/PRIVACY.md).

## Download

Prosa is brand new. It is not in the Play Store: you install it from GitHub, and we are working on publishing it on F-Droid, the catalogue of free software apps for Android.

For now you install it by hand from GitHub, the site where its code lives. It takes a few steps, and works on Android 10 or later.

[Download for Android](https://github.com/aborruso/prosa/releases/latest) · [How to install it, step by step](install.html)

---

[Source code](https://github.com/aborruso/prosa) on GitHub, under the MIT licence. How to use every feature, step by step: the [Prosa guide](guide.html). [Italiano](it/)
