# Android developer verification and Prosa's package name (issue #296)

Researched 2026-12-09. All pages below were read on that date. The developer.android.com pages were read as text. The Play Console Help pages (support.google.com) were downloaded with `curl ...?hl=en`, and each sentence quoted here was found by grep in the raw HTML. The developer.android.com pages have no single "last updated" date; the FAQ dates each answer, and those dates are given where used. "Interpretation" marks reasoning that is mine, not Google's.

## Short answer

1. **Timeline, as of 2026-12-09.** Two different things are in force.
   - **Google Play policy, everywhere Play operates:** "Effective September 30, 2026, all Play packages must be registered", and unregistered apps "will be removed from Play" [5]. A new app created in Play Console is registered automatically [3].
   - **Install checks on devices:** these only apply in Brazil, Indonesia, Singapore and Thailand, only to installs from seven listed stores, and only on certified devices running Android 8 or later [1][2][4]. In Italy, and for GitHub or F-Droid installs anywhere, nothing is enforced yet [4]. Google says it will roll this out globally "in 2027", with no date or region order [1][2][8].
2. **Requirements.**
   - **Verified identity.** An existing Play identity already counts [3]. An organization needs a D-U-N-S number, a website verified in Google Search Console, and official documents [7].
   - **Registered package names.** Registering a name links it to one or more SHA-256 signing-certificate fingerprints. An *existing* name (one that already has installs) also needs proof of ownership: you upload a release APK, signed with the private key, that carries an `adi-registration.properties` snippet in `assets/` [2][6].
3. **Can `io.github.aborruso.prosa` go to the andrea.borruso@ondata.it Play account? Yes, as far as the documentation says.**
   - Who may register a name is decided by signing key and known installs, not by account or domain [6][13].
   - Prosa's key is the only one that has ever signed this package. So it should be eligible under any of the three rules (interpretation).
   - Play Console says: "If you have been using the name outside of Google Play, you can still use it on Google Play" [3].
   - The aborruso@gmail.com Play account was closed on 2024-03-31. Prosa's first commit is dated 2026-12-04, so the package name was never in that account.
4. **Does the Play registration cover the GitHub and F-Droid copies? Yes, if they are signed with a key registered on that package.**
   - Registration links the *package name* to *keys*, whatever the download source [2]. Play Console is "the single place" for apps on and off Play [4].
   - The open-source guide says that when the repository "uses your signing key to distribute the app, you don't need to complete any further steps" [10]. That is Prosa's F-Droid plan (ADR 0001).
   - **The catch is Play App Signing.** New Play apps default to a Google-generated signing key [11]. In that case the Play copy carries a different certificate from GitHub and F-Droid, so the Prosa key has to be added to the same package as an additional key [6]. In that case people also could not move between channels without uninstalling. Uploading the Prosa key to Play ("Generate the app signing key you want to use for all app stores and transfer a copy of it to Google") keeps one key across all three channels [11]. That choice belongs to the map's signing decision.
5. **Is `io.github.aborruso` a problem now that the repository is onData's? No rule I read says so.**
   - No page I read links a package name to a domain, an account name or an organization.
   - The only naming rules I found:
     - package names are "unique and permanent" and "can't be deleted or re-used" [12];
     - a name used by several keys is resolved by the install-share rules [6][13].
   - An organization account does need a website verified in Search Console [7]. No page links that website to the package name.
   - Because names are permanent, changing the ID now would cut existing installs off from updates. That cost is real, and no rule asks for it.

## 1. Timeline: what is in force where (2026-12-09)

| Date | What | Source |
|---|---|---|
| August 2026 | APIs, limited distribution accounts (up to 50 devices, no ID, no fee), and the "advanced flow" for sideloading unregistered apps all launch | [1][2][4] |
| 2026-09-30 | Install checks begin for "all users who install apps from participating stores in Brazil, Indonesia, Singapore, and Thailand on certified devices running Android 8 (API level 26) or higher" | [1] |
| 2026-09-30 | Play: "all Play packages must be registered ... Apps not registered by Sep 30, 2026 will be removed from Play" | [5] |
| 2027 | "expand these protections globally for all apps on certified Android devices in 2027". No month is given, and the EU is not named | [1][2][8] |

The participating stores are Google Play, HONOR App Market, OPPO App Market, Samsung Galaxy Store, Palm Store, V-Appstore and Xiaomi GetApps [2][8]. The FAQ says:

> "If you distribute your app through other stores, or if users sideload your app directly, these new verification requirements won't apply to your app yet." (last updated July 15, 2026) [4]

So in Italy today, a GitHub or F-Droid install of Prosa behaves as before. Once the checks reach a region, an unregistered app can be installed only with ADB or through the advanced flow. The advanced flow is a one-time setup: turn on developer options, restart, wait 24 hours, then authenticate. Updates to unregistered apps fail if the advanced flow is turned off again [4].

## 2. Requirements

- **Which console.** "If you have a Play Console account, use it to complete the verification requirements." For apps both on and off Play, the existing Play Console account gets "new functionality to register your apps outside of Google Play and keys" [2]. The Android Developer Console is for developers who distribute *only* outside Play [2][13].
- **Identity.** "For most Play developers, no new action is required for identity verification. Your existing verified identity ... meets this requirement" [3]. Full verification needs:
  - for an individual: government photo ID and proof of address;
  - for anyone: an email address and a phone number, both checked by OTP;
  - for an organization, in addition: a D-U-N-S number, a "website ... verified using Google Search Console", and official documents [7]. Getting a D-U-N-S number "can take up to 28 days" [4].
- **Package names.** "Package name registration: The process of creating a formal, verifiable link between your app's unique package name and signing keys" [2]. Play Console's steps [6]:
  - *New* package name ("never been seen on Android"): give the SHA-256 public-key certificate, and nothing more.
  - *Existing* package name ("has installs"): pick your key from a list of eligible fingerprints. Then prove you hold it: copy the snippet into `assets/adi-registration.properties`, build a release APK signed with that key, and upload it.
  - "Once you have registered a package name, you can add additional keys", with the same APK-upload proof [6].

## 3. Who owns a package name

The eligibility rules are the same in Play Console [6] and the Android Developer Console [13]:

| Scenario | Who can register directly |
|---|---|
| Majority key holder | "The key that accounts for over 50% of total known installs has priority." |
| 50+ installs | "If no single key has >50% of installs, all keys with 50 or more installs are eligible." |
| Under 50 installs | "any key can be used on a first-come, first-served basis. Once one developer registers, others must submit a request." |

A developer whose key is not eligible can still ask Google, with a rationale, and the request "may be rejected" [6]. FAQ: "If you lose your signing key you won't be able to register your packages" (March 23, 2026) [4].

Applied to Prosa (interpretation):
- Only the Prosa key has ever signed `io.github.aborruso.prosa`, so whichever rule applies, that key is the one eligible.
- Prosa is a few days old, so it probably has fewer than 50 known installs. Under that rule the name goes to whoever registers first. That is a reason to register early.
- I cannot see Google's count of known installs. Whether Google treats the name as "new" or "existing" decides whether the `adi-registration.properties` proof is needed. Both points are assumptions.

## 4. One registration for Play, GitHub and F-Droid

- **Scope.** The requirements apply to apps on certified devices "regardless of your app's download source" [2]. FAQ: "developers with a Play Console account can use it as the single place to manage all their verification requirements, including for their apps distributed outside of Play" (September 3, 2025) [4]. Play Console help: "You may proceed to register any Android apps that you distribute outside of Google Play" [5].
- **F-Droid with our signature.** "If the open-source repository uses your signing key to distribute the app, you don't need to complete any further steps" (new app). For an existing app in the same situation, follow the normal package-name registration [10]. Only repositories that *re-sign* need their key added [10].
- **Interpretation.** What gets registered is the pair (package name, key), not a channel. So one registration in the onData Play account covers every APK signed with a registered key, wherever it was downloaded. There is no separate registration for GitHub or F-Droid.
- **Play App Signing decides how many keys.** For a new app, "Google uses this key to sign the final APKs delivered to users' devices. You can have Google generate this key, or you can provide your own." To use one key in every store: "Generate the app signing key you want to use for all app stores and transfer a copy of it to Google when you configure Play App Signing" [11]. If Prosa uploads its own key, one key is registered and all three channels share a certificate. If Google generates the key, Play's key and Prosa's key both have to be registered on the package, and the Play copy cannot update GitHub or F-Droid installs.
- **Release pipeline note.** If the ownership proof is triggered, the snippet has to go into a release APK signed with the Prosa key. The same is true for an additional key. The open-source guide does exactly this: it publishes a version that carries the snippet [10]. If Prosa ever needs the proof, `adi-registration.properties` would ship in an APK, and that APK has to stay reproducible for F-Droid (ADR 0001).

## 5. `io.github.aborruso` under onData

I read the five developer.android.com verification guides [1][2][3][4][13], the full-distribution guide [7], the open-source guide [10], and five Play Console Help articles [5][6][9][11][12]. None of them links a package name to a domain, a GitHub account or an organization name.

- The organization requirement is a "verified website" in Search Console [7]. It proves the organization's identity and is not compared with the package name, as far as these pages say.
- Play Console says package names are "unique and permanent" and "can't be deleted or re-used" [12].
- Interpretation: keeping `io.github.aborruso.prosa` under an onData account (personal or organization) raises no documented problem. Renaming it would make a new app on every channel and would strand existing installs. Research #267 reached the same conclusion for F-Droid.

## Not confirmed from a primary source

- **Off-Play registration before the first Play app exists.** No page says whether a brand-new Play account can register `io.github.aborruso.prosa` from the Android developer verification page before it creates the app. Creating the app in Play Console registers the name automatically [3].
- **Which key the automatic registration records** when an app is created in Play Console with Play App Signing: the upload key, the Google-generated key, or the key we uploaded. None of the pages says.
- **Moving a registered package name between accounts or consoles.** None of the pages I read covers this. It matters if the account type, personal or organization, changes later.
- **Known installs.** Google's count for Prosa is not visible to us. So is whether Google sees the name as "new" or "existing", which decides whether the APK proof is needed.
- **Global dates.** "2027" has no month and no region order. The EU is not mentioned [1][8].
- **Archive.** The Play Console Help pages show no last-updated date.

## Citations

1. Android developer verification (overview): https://developer.android.com/developer-verification
2. Android developer verification, guides: https://developer.android.com/developer-verification/guides
3. Register on Google Play Console: https://developer.android.com/developer-verification/guides/google-play-console
4. Frequently asked questions (per-answer dates): https://developer.android.com/developer-verification/guides/faq
5. Play Console Help, "Registering Play package names": https://support.google.com/googleplay/android-developer/answer/16984799
6. Play Console Help, "Registering Android package names": https://support.google.com/googleplay/android-developer/answer/16761053
7. Full distribution accounts: https://developer.android.com/developer-verification/guides/full-distribution
8. Android Developers Blog, "Android developer verification: Building a safer ecosystem together", 2026-06-18: https://android-developers.googleblog.com/2026/06/android-developer-verification.html
9. Play Console Help, "Play Console Requirements" (3.4: register package names; D-U-N-S for organizations): https://support.google.com/googleplay/android-developer/answer/10788890
10. Register an app on open-source registry: https://developer.android.com/developer-verification/guides/open-source-app-registration
11. Play Console Help, "Use Play App Signing": https://support.google.com/googleplay/android-developer/answer/9842756
12. Play Console Help, "Create and set up your app": https://support.google.com/googleplay/android-developer/answer/9859152
13. Register on Android Developer Console: https://developer.android.com/developer-verification/guides/android-developer-console
