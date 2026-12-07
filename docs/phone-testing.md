---
type: Playbook
title: Testing on a phone
description: adb, scrcpy to see the phone on the desktop, and the checks before touching the screen.
resource: https://github.com/Genymobile/scrcpy
tags: [android, adb, scrcpy, testing]
timestamp: 2026-12-07
---

# Connect

- USB cable that carries data, USB debugging on, and the computer allowed on the phone.
- `adb devices -l` must list the phone as `device`. If the list is empty, Windows may see the phone only over Bluetooth: check the cable and the USB mode (file transfer, not charging only).

# See the phone on the desktop: scrcpy

[scrcpy](https://github.com/Genymobile/scrcpy) mirrors the phone in a window and lets you use it with mouse and keyboard. On Windows: `winget install Genymobile.scrcpy`.

```bash
scrcpy --window-title "Phone" --stay-awake
```

Start it from a shell that keeps running (in the background), not with a detached `Start-Process` that hides its errors. Several adb commands below work while scrcpy runs.

# Open a page in Prosa

```bash
adb shell am start -W -a android.intent.action.VIEW -d "<url>" -p io.github.aborruso.prosa
adb exec-out screencap -p > screen.png
adb logcat -d | grep -iE "chromium|ERR_"
```

`-p io.github.aborruso.prosa` sends the link to Prosa even when it is not the default browser. With Git Bash, set `MSYS_NO_PATHCONV=1` first, or it rewrites paths such as `/sdcard/...`.

# Look inside Prosa's WebView

When the phone behaves differently from a desktop browser, look at the page inside Prosa itself.

1. Build an APK with WebView debugging on: in `MainActivity.onCreate`, add `WebView.setWebContentsDebuggingEnabled(true)`. **Never commit it**: undo the line right after the build, and install a normal build when done.
2. Forward the WebView's debugging socket and list its pages:
   ```bash
   adb forward tcp:9333 localabstract:webview_devtools_remote_$(adb shell pidof io.github.aborruso.prosa | tr -d '\r')
   curl -s localhost:9333/json
   ```
   The page being read and the reading view (`http://tauri.localhost/`) are listed separately.
3. Run JavaScript in a page through its `webSocketDebuggerUrl` with the DevTools protocol (`Runtime.evaluate`), from a small Node script. The extraction script (`src-tauri/gen/android/app/src/main/assets/extract.js`) can be run there too, to see what Prosa gets.
4. `adb forward --remove tcp:9333` when done.

To see when a page's text arrives (#206), evaluate the same expression every few hundred milliseconds after the page starts loading: `document.readyState` and the words in `article`, or the extraction script's result.

Automated requests to a site from the computer (headless Chrome, curl) share the phone's network: a site with a bot check can then show it in Prosa too (wsj.com, 2026-12-06). The person solves it on the phone; the agent never does.

A release build's preferences and databases cannot be read with adb (`run-as` needs a debuggable app): look at them through the app's own screens.

# Before touching the screen

Taps at fixed coordinates land on whatever is on screen. Twice they opened an ad and a link in a page instead of Prosa's menu. Before every tap:

1. Check that Prosa is on top:
   ```bash
   adb shell dumpsys activity activities | grep -m1 topResumedActivity
   ```
   It must name `io.github.aborruso.prosa/.MainActivity`.
2. Read the screen with uiautomator and tap an element by its bounds, not by remembered coordinates:
   ```bash
   adb shell uiautomator dump /sdcard/u.xml && adb shell cat /sdcard/u.xml
   ```

# Pages for screenshots

Public pages used for the site and the guide, so that new screenshots show the same thing:

- **A commercial article**, with trackers and ads to block: [Delivery robots are learning sidewalk manners](https://www.foxnews.com/tech/delivery-robots-learning-sidewalk-manners) (Fox News). It is the "before" in Chrome and the "after" in Prosa on the home page, and the menu with the count of blocked trackers and ads in the guide.
- **Wikipedia**, for the reading view, the original page and the appearance panel: [Faro](https://it.wikipedia.org/wiki/Faro) in Italian, [Lighthouse](https://en.wikipedia.org/wiki/Lighthouse) in English. A preferred view already set on the site shows as a check on the book: remove it for the screenshots, then put it back.
- **A page that cannot be read**, for the grey book: [OpenStreetMap](https://www.openstreetmap.org/).
- **A long article**, for the scrollbar on the Readability page: [Governing the lifecycle of urban open data platforms](https://www.cambridge.org/core/journals/data-and-policy/article/governing-the-lifecycle-of-urban-open-data-platforms-lessons-from-city-dashboard-discontinuity/E32D7051F5C9E66DF82EDFBE9B79A6E1) (Cambridge Core), in Chrome while scrolling and in Prosa with the handle halfway.
- **F-Droid screenshots** (`fastlane/.../phoneScreenshots`), 1080×2272 without the status bar: the reading view, the appearance panel and the menu on [Lettura](https://it.wikipedia.org/wiki/Lettura) in Italian and [Reading](https://en.wikipedia.org/wiki/Reading) in English, with the phone owner's own settings; the fourth, History, shows a filtered history and is kept as it is.

# Privacy

- Test with public pages. Do not open the phone owner's private documents or accounts, even when they are the case being reported: find a public page that shows the same problem.
- Do not send anything from share sheets during a test: close them with the Back key.
