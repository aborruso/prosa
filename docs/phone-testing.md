---
type: Playbook
title: Testing on a phone
description: adb, scrcpy to see the phone on the desktop, and the checks before touching the screen.
resource: https://github.com/Genymobile/scrcpy
tags: [android, adb, scrcpy, testing]
timestamp: 2026-12-05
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

# Privacy

- Test with public pages. Do not open the phone owner's private documents or accounts, even when they are the case being reported: find a public page that shows the same problem.
- Do not send anything from share sheets during a test: close them with the Back key.
