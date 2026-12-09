# What Play's policies and App content forms ask of a browser like Prosa (issue #295)

Researched 2026-12-09. I read the sources on that date. Google's help pages show no publication date unless one is given below. For the five Play Console Help pages marked "raw" in the citations I quote text fetched with `curl` and stripped of HTML; the others I read through a summarising fetcher, and I quote them only where noted. Play Store listings were fetched on 2026-12-09 with `curl` (`hl=en_US`, `gl=US`), so the ratings shown are the US (ESRB) labels. Facts about Prosa come from `PRIVACY.md`, `design/SPEC.md`, the AndroidManifest, `MainActivity.kt`, `InfoActivity.kt`, `values/strings.xml` and `app/build.gradle.kts` at v0.13.2.

Labels used below:
- **Unverified:** I could not confirm it from a primary source, or it can only be seen inside Play Console.
- **Interpretation:** my own reasoning, not something a source says.

## Short answer

1. **Location is the one real obstacle.** Prosa targets API 37 and declares `ACCESS_FINE_LOCATION`. Google's "Minimum Scope" policy says every app requesting precise location must complete a Play Console declaration, available from December 2026 and mandatory from 2027-01-27, with 60-day self-extensions [1]. The declaration has a ready-made use case, **Browser Location Access**: "Relaying precise location data to third-party websites or web applications at the user's request to enable site-specific functionality" [1]. Three routes, to be decided in the grilling tickets, not here:
   - declare fine location under Browser Location Access and justify why the location button or coarse location is not enough [1];
   - drop `ACCESS_FINE_LOCATION` and keep only coarse (the page asks for a declaration only from apps requesting fine location [1]);
   - use the Android 17 location button with `onlyForLocationButton` [1]. **Unverified:** whether a location-button grant reaches WebView geolocation at all.
   No background location is used, so the background location declaration does not apply [2].
2. **Data safety: very probably "no data collected, no data shared".** Google: "You do not need to declare data collection from a webview in which users are navigating the open web", and the same for sharing [3]. Prosa sends nothing to its developer, has no SDKs in its Gradle dependencies, and processes the reading view on the phone [3][PRIVACY.md]. **Interpretation:** DuckDuckGo search and Safe Browsing fall outside the form too (reasoning in section 2). The closest comparable, Privacy Browser (WebView, EasyList blocking), declares "No data collected" and "No data shared with third parties" on Play.
3. **Privacy policy: `PRIVACY.md` mostly fits, with three gaps.** The policy must be linked in Play Console **and within the app** [4]. Prosa's About screen links the guide but not the privacy notes (checked). The User Data policy also asks for "Developer information and a privacy point of contact or a mechanism to submit inquiries", "The developer's data retention and deletion policy", and that the entity named on the store listing appears in the policy; the URL must be "active, publicly accessible and non-geofenced (no PDFs) and is non-editable" [5].
4. **Prominent disclosure.** The User Data policy requires an in-app disclosure where data use "may not be within the reasonable expectation of the user" [5]. **Interpretation:** Prosa already shows its own dialog "<site> wants to know your location", Allow/Block, before Android's runtime prompt, and only when a page asks; that is the case a user expects. Google's text for foreground-only location does not set a separate disclosure rule [2][1].
5. **Ad blocking is allowed in practice.** The Device and Network Abuse policy forbids "Apps that block or interfere with another app displaying ads" [6]. Prosa blocks requests made by pages it loads itself, in its own WebView; it touches no other app. **Interpretation:** that is not "another app". Play itself carries browsers that block ads in their own pages and say so in the listing: Brave ("Free built-in Adblock"), Firefox Focus ("FASTER BROWSING WITH AD BLOCKING & TRACKING PROTECTION"), DuckDuckGo ("Our browser blocks most video ads"), Privacy Browser ("Integrated EasyList ad blocking").
6. **Content rating and target audience.** An IARC rating is mandatory; unrated apps can be removed [7]. Every comparable browser checked shows "Everyone" plus the interactive element **"Unrestricted Internet"** on the US listing. Target audience: declare an age group; if it includes children under 13, the Families policy applies [8]. **Unverified:** which questionnaire category and answers produce "Unrestricted Internet".
7. **No browser-specific declaration found.** Being selectable as the default browser needs no Play declaration that I could find. `QUERY_ALL_PACKAGES` would need one (browsers are a permitted use) [9], but Prosa uses `<queries>` instead (checked in the manifest). Other App content items: ads "No" [4], sign-in details not needed (no login) [4], no high-risk permissions [4]. **Unverified:** news, health, financial features, government and advertising ID declarations; see section 7.

## 1. Location

### What the policy says

Play Console Help, "Minimum Scope: Foreground Location Access and the Location Button" [1] (raw):

> For apps targeting Android 17 (API level 37) and higher, the Android location button is the required minimum scope method for obtaining precise location for "transactional" (one-time) use cases.

> All apps requesting precise location (ACCESS_FINE_LOCATION) must complete a declaration in the Play Console to demonstrate access needs and justify why the location button or coarse location is insufficient.

The declaration asks two questions: "1. Which user-facing features in your app require ACCESS_FINE_LOCATION?" and "2. Explain why ACCESS_COARSE_LOCATION or LocationButton is not sufficient and you need ongoing ACCESS_FINE_LOCATION." One row of the use-case table [1]:

> Browser Location Access | Relaying precise location data to third-party websites or web applications at the user's request to enable site-specific functionality | A browser passing location to a retail website to autofill a shipping address

Timeline [1]:

> April 15, 2026: We announced the new Minimum Scope permission policy for location access.

> December 2026: The declaration for apps using precise location will be available.

> January 27, 2027: Policy compliance is mandatory for all apps. 60 day self extensions will be available in Play Console. After this date, all apps in scope are subject to enforcement if not compliant.

> All apps—both new and existing—that target Android 17+ must comply with these requirements. Updates to existing apps that do not meet these standards may be rejected.

The FAQ adds a tension: "Can I still use the standard ACCESS_FINE_LOCATION permission? Only if your app has a core, persistent feature (for example, turn-by-turn navigation) that cannot be served by a one-time button or coarse location." **Interpretation:** a browser's location is per site and on request, which is closer to "transactional" than to "persistent"; the Browser Location Access row suggests Google expects browsers to declare, but the FAQ suggests a reviewer could push towards the button. Which way review goes is **unverified**.

The older "Location Permissions" policy [2] ties the permission declaration and the prominent disclosure to **background** location, and says "Apps should request the minimum scope necessary (such as coarse instead of fine, foreground instead of background)" (via fetcher).

### What Prosa does

- Manifest: `ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION`, no `ACCESS_BACKGROUND_LOCATION`.
- `MainActivity.kt`, `onGeolocationPermissionsShowPrompt`: when a page asks, Prosa shows its own dialog with `location_ask` ("%1$s wants to know your location"), **Allow** / **Block**, remembered per site. Only after Allow does `giveLocation` launch Android's runtime request for both fine and coarse.
- `PRIVACY.md`: "It asks Android for the location only when a site asks for it and you allow that site: the location then goes to that site, as in any browser."

### Routes (not chosen here)

| Route | Play effort | Effect for people | Open question |
|---|---|---|---|
| Keep fine, declare "Browser Location Access" | Declaration + justification | Sites get precise location, as in Chrome | Whether review accepts it, given the FAQ |
| Coarse only | None found [1] | Maps, "near me" and delivery sites get a rough position | How many sites degrade |
| Location button (`onlyForLocationButton`) | None for fine [1] | Precise for one session | **Unverified:** whether the button grant reaches WebView geolocation; UI work |

## 2. Data safety form

Play Console Help, "Provide information for Google Play's Data safety section" [3] (raw):

> You do not need to declare data collection from a webview in which users are navigating the open web.

> You do not need to declare data sharing from a webview in which users are navigating the open web.

The same page counts data "transmitted off device from your app by libraries and/or SDKs used in your app", exempts data "only processed locally on the user's device", and requires the form and a privacy policy link even from apps that collect nothing; those can declare that no data is collected or shared (via fetcher). The change log's latest entry is 2023-12-05 (via fetcher).

How Prosa's parts map (interpretation unless marked checked):

| Part | Leaves the phone? | Form |
|---|---|---|
| Reading view, history, preferences, filter lists | No (`PRIVACY.md`) | Not declared: on-device only [3] |
| Pages the person opens, in the WebView | To the sites | Not declared: open web [3] |
| DuckDuckGo search | Query goes to duckduckgo.com, opened as a page in the WebView | Interpretation: it is a page on the open web the person navigates to; the query is in the URL. Not declared. |
| Google Safe Browsing | Done by Android System WebView, not by code in Prosa | Interpretation: not an SDK in Prosa (checked: `build.gradle.kts` has only androidx, Material and test libraries, no `gms`/Firebase). Not declared. |
| WebView diagnostics | Android docs: "Data is only uploaded from an app if the user consents **and** the app doesn't opt out" [10]. Prosa does not set `MetricsOptOut` (checked) | Interpretation: user-consented WebView diagnostics are Google's, not Prosa's. Adding `MetricsOptOut` would remove the question; not decided here. |
| Android backup | Google backup, if on | Interpretation: system service, not declared |

Comparable listings (Data safety pages, 2026-12-09):

| App | Engine | Data shared | Data collected |
|---|---|---|---|
| Privacy Browser (`com.stoutner.privacybrowser.standard`) | Android WebView | No data shared with third parties | No data collected |
| Firefox Focus | GeckoView | No data shared | App info and performance, App activity |
| Firefox | GeckoView | No data shared | App activity, App info and performance, Location, Personal info, Device or other IDs |
| DuckDuckGo | Android WebView | No data shared | App info and performance, App activity, Personal info |
| Brave | Chromium | No data shared | Personal info, Financial info, Location, Device or other IDs, App info and performance |

Only one comparable (n=1, Privacy Browser) matches Prosa's model of no telemetry. I did not check its default search engine or Safe Browsing setting, so the match is about telemetry, not every detail. The others collect what their own telemetry, sync or accounts send; none declares sharing.

## 3. Privacy policy

Play Console Help, "Prepare your app for review" [4] (raw):

> You must link to a privacy policy on your store listing and within your app, even if your app doesn't access personal or sensitive user data or target children.

User Data policy [5] (raw), what the policy must contain and where it must live:

> Developer information and a privacy point of contact or a mechanism to submit inquiries.

> The developer's data retention and deletion policy.

> The entity (for example, developer, company) named in the app's Google Play store listing must appear in the privacy policy or the app must be named in the privacy policy.

> Please make sure your privacy policy is available on an active, publicly accessible and non-geofenced URL (no PDFs) and is non-editable.

Against `PRIVACY.md`:

- **App named:** yes, "Prosa". The entity rule is met through the app name [5].
- **Point of contact:** "For questions, open an issue". Interpretation: a "mechanism to submit inquiries" [5], but it needs a GitHub account; an email address would be safer. **Unverified** whether review accepts it.
- **Retention and deletion:** history deletes itself after 90 days and can be cleared; other data is on the phone. There is no sentence that says "uninstalling Prosa deletes everything" or names the retention of what the developer holds (nothing). Interpretation: one or two sentences would close the gap.
- **Developer information:** no developer or organisation name. Interpretation: needed once the developer account and public name are decided (#293).
- **In-app link:** missing. `InfoActivity.kt` and `strings.xml` link only the guide (`guide_url`); no string or code points to `PRIVACY.md`. The site's home page links it ([site/index.html](../site/index.html) line 193).
- **URL:** `https://github.com/ondata/prosa/blob/main/PRIVACY.md` is public, not geofenced, not a PDF. "Non-editable" is **unverified** for a GitHub blob URL: interpretation, it means not editable by the public, which GitHub meets. A page on the site (`ondata.github.io/prosa/...`) would avoid the question.

## 4. Prominent disclosure

User Data policy [5] (via fetcher): the disclosure is required where data use "may not be within the reasonable expectation of the user of the product or feature in question"; it "Must be within the app itself, not only in the app description or on a website" and must appear before the runtime permission. Example violation: "An app collects device location but does not have a prominent disclosure explaining which feature uses this data".

Interpretation: Prosa's per-site dialog (section 1) comes before Android's prompt and names the site that wants the location. It does not say what Prosa itself does with the location (it passes it to the site and keeps nothing). If review asks for a disclosure, that dialog is the place to add one sentence, e.g. "Prosa passes your location to <site> and keeps nothing". **Unverified:** whether a browser's foreground, per-site location needs a disclosure at all; the foreground pages [1][2] do not require one.

## 5. Ad blocking and "interfering with other apps"

Play Console Help, "Device and Network Abuse" [6] (raw), under "Examples of common Device and Network Abuse violations":

> Apps that block or interfere with another app displaying ads.

The Ads policy says "Ads may only be displayed inside of the app serving them" and that ads "must not interfere with other apps, ads, or the operation of the device" (via fetcher) [11]. Neither page mentions browsers or ad blockers by name.

Interpretation: the rule is about another **app** displaying ads. Prosa blocks network requests of web pages inside its own WebView (`shouldInterceptRequest`, filter lists shipped in the APK, `PRIVACY.md`); it does not run a VPN, a proxy or an accessibility service and cannot see other apps. The listings above show Play accepting the same thing in Brave, Firefox Focus, DuckDuckGo and Privacy Browser, whose descriptions say they block ads (quoted in the short answer).

The same policy also lists "Apps or third party code (for example, SDKs) containing a webview with added JavaScript Interface that loads untrusted web content" [6]. Checked: the WebView that loads sites is a plain `WebView` with no JavaScript interface; the reading view uses `addWebMessageListener` limited to `http://tauri.localhost`. Tauri's `wry` 0.58.2 adds an `ipc` JavaScript interface only in its fallback branch, when the WebView lacks the web message listener feature, and only on the reading view's WebView. Not checked: whether that WebView ever loads remote content.

## 6. Content rating and target audience

Play Console Help, content ratings [7] (via fetcher): "All apps must have a content rating from the IARC to be on Google Play"; unrated apps can be removed; a new questionnaire is due when content changes.

US listings, 2026-12-09 (rating and interactive elements from the page data):

| App | Rating (US) | Interactive elements |
|---|---|---|
| Privacy Browser | Everyone | Unrestricted Internet |
| DuckDuckGo | Everyone | Unrestricted Internet |
| Firefox | Everyone | Unrestricted Internet |
| Firefox Focus | Everyone | Users Interact, Unrestricted Internet |
| Brave | Everyone | Unrestricted Internet |

**Unverified:** the questionnaire category and the question that yields "Unrestricted Internet"; neither Google page I read lists the questions, and the IARC site page I tried returned 404. Visible only inside Play Console.

Target audience [8] (via fetcher): "Select the age group(s) that your app targets"; apps for children under 13 must follow the Families policy, including Families Self-Certified Ads SDKs. Interpretation: a browser with unrestricted internet access is not designed for children; choosing 13+ (or 18+) keeps Prosa out of the Families policy. Which age group is a decision for the maintainer.

## 7. Other declarations

From "Prepare your app for review" [4] (via fetcher, except the privacy sentence quoted above): every app declares **ads** ("You must declare whether your app contains ads"; Prosa: no); **sign-in details** only if parts of the app need login (Prosa: none); **target audience**; **content rating**; a **permissions declaration** only for high-risk or sensitive permissions such as SMS or Call Log (Prosa: none besides location, section 1).

- **Package visibility:** `QUERY_ALL_PACKAGES` needs a declaration; "Permitted uses include device search, antivirus apps, file managers, and browsers" [9] (via fetcher). Prosa does not request it; its manifest uses `<queries>` for "Open in another browser".
- **Default browser:** I found no Play declaration for apps that can be the default browser. Prosa only has the `VIEW` `http`/`https` intent filter.
- **Advertising ID:** apps targeting Android 13+ that use it declare the `AD_ID` permission [12]. Prosa has no Play services or ads dependency, so nothing should merge it in. **Unverified:** the merged manifest of a release build, and the form in Play Console that asks whether the app uses the advertising ID.
- **News apps, health apps, financial features, government apps:** **unverified**; I found no Google page in this session saying whether a browser must answer them. Interpretation: Prosa is none of these and would answer "no" where asked.

## Citations

1. Play Console Help, "Minimum Scope: Foreground Location Access and the Location Button", https://support.google.com/googleplay/android-developer/answer/17033915 (raw, read 2026-12-09).
2. Play Console Help, "Location Permissions", https://support.google.com/googleplay/android-developer/answer/9799150 (via fetcher, read 2026-12-09).
3. Play Console Help, "Provide information for Google Play's Data safety section", https://support.google.com/googleplay/android-developer/answer/10787469 (raw, read 2026-12-09).
4. Play Console Help, "Prepare your app for review", https://support.google.com/googleplay/android-developer/answer/9859455 (raw for the privacy sentence, read 2026-12-09).
5. Play Console Help, "User Data", https://support.google.com/googleplay/android-developer/answer/10144311 (raw for the privacy policy sentences, read 2026-12-09).
6. Play Console Help, "Device and Network Abuse", https://support.google.com/googleplay/android-developer/answer/9888379 (raw, read 2026-12-09).
7. Play Console Help, "Content ratings", https://support.google.com/googleplay/android-developer/answer/9898843 (via fetcher, read 2026-12-09); questionnaire steps at https://support.google.com/googleplay/android-developer/answer/188189.
8. Play Console Help, "Target audience and content", https://support.google.com/googleplay/android-developer/answer/9867159 and https://support.google.com/googleplay/android-developer/answer/9285070 (via fetcher, read 2026-12-09).
9. Play Console Help, "Use of the broad package (App) visibility (QUERY_ALL_PACKAGES) permission", https://support.google.com/googleplay/android-developer/answer/10158779 (via fetcher, read 2026-12-09).
10. Android Developers, "Manage WebView objects" (Safe Browsing, metrics opt-out), https://developer.android.com/develop/ui/views/layout/webapps/managing-webview (read 2026-12-09).
11. Play Console Help, "Ads", https://support.google.com/googleplay/android-developer/answer/9857753 (via fetcher, read 2026-12-09).
12. Play Console Help, "Advertising ID", https://support.google.com/googleplay/android-developer/answer/6048248 (via fetcher, read 2026-12-09).
13. Google Play listings and Data safety pages, fetched 2026-12-09 with `hl=en_US&gl=US`: `com.stoutner.privacybrowser.standard` (updated Mar 30, 2026), `com.duckduckgo.mobile.android` (Dec 7, 2026), `org.mozilla.firefox`, `org.mozilla.focus` (Dec 4, 2026), `com.brave.browser` (Dec 2, 2026); `https://play.google.com/store/apps/details?id=<id>` and `https://play.google.com/store/apps/datasafety?id=<id>`.
