# Which filter lists should Prosa ship, for trackers and for ads? (issue #182)

Researched 2026-12-06. Every list was downloaded on that date. Rule counts come from my own parse of those files. Parser compatibility was measured by running each list through `adblock` 0.13.6 (crates.io, the current adblock-rust release) in a small test harness. "Interpretation" marks legal reasoning that is mine, not a source's.

## Short answer

**Trackers (always blocked): EasyPrivacy + uBlock filters – Privacy.** I also recommend adding the exception lines (`@@` and `$badfilter`) of **uBlock filters – Unbreak**, but that is a decision for the maintainer (see D2).
- Unbreak is not exceptions-only: 453 of its network rules block, 293 of them with `redirect=`. Adding the whole list would make those blocks always-on.
- Total, measured with the whole of Unbreak included: about 60,000 network rules, 2.0 MB of text (0.58 MB gzipped), and a 2.8 MB serialized network engine.
- EasyPrivacy parses almost completely in adblock-rust (2 of its network rules fail).
- uBO Privacy loses 277 of 1,508 network rules (264 unrecognised options, mostly `urlskip`; 13 unsupported `redirect-rule` / `removeparam` forms).
- uBO Unbreak loses 100 of 1,950.

**Ads (can be turned off per site): EasyList + uBlock filters (Ads) + EasyList Italy.**
- Total: about 60,700 network rules plus 44,800 cosmetic rules (kept for later), 4.8 MB of text (1.46 MB gzipped), and a 2.9 MB serialized network engine.
- The rules that fail to parse are mostly `$popup` rules. Those matter only for popup handling, which is not request blocking.

**Do not ship:**
- **Peter Lowe's list.** The licence that uBO's licence table attributes to it, the "McRae GPL", forbids any use that makes money. Whether that licence formally covers the file is unclear (see §1), but either way there is no clear free licence. The list also mixes ads and trackers in one flat list of domains, so it cannot be split.
- **AdGuard Tracking Protection.** It is 17 MB and 500k rules, mostly CNAME lists, and builds a 26 MB engine.
- **AdGuard Base**, for a minimal set. It is 4.45 MB. The build measured is the "without EasyList" one, and only 605 of its 14,958 domains also appear in EasyList, so it does add real coverage. It is a candidate for later, not a duplicate.

**Licences.** These all allow redistribution:
- EasyList, EasyPrivacy and EasyList Italy: GPL-3.0+ or CC BY-SA 3.0+, at your choice.
- uBlock Origin's lists: GPL-3.0.

Shipping them as separate, unmodified text files next to MIT code is, in my reading, an "aggregate" under GPLv3 §5 (interpretation). Prosa must ship the licence texts and the attribution.

**The split between trackers and ads is clean at the domain level.** EasyList and EasyPrivacy share only 61 of about 98,000 blocked domains. The split is not clean at the policy level: EasyPrivacy and uBO Privacy block some ad-tech as tracking:
- Google Ad Manager's `gpt.js`
- Taboola
- Outbrain
- Criteo

So "ads on for this site" will **not** bring those back.

## Comparison table

Network and cosmetic counts are rule lines (comments and blank lines excluded). "adblock-rust fails" counts rules the 0.13.6 parser rejects. The engine size is `Engine::serialize()` with network rules only.

| List | Licence | Text size | Network rules | Cosmetic rules | adblock-rust fails | Engine (network) | Upstream `Expires` / activity | Category |
|---|---|---|---|---|---|---|---|---|
| **EasyList** | GPL-3.0+ or CC BY-SA 3.0+ [1] | 2.13 MB | 56,203 | 24,887 | 2,767 (2,766 = `$popup`) | 2.26 MB | 4 days; very active repo (8,141 commits in 30 d, automated and manual not separated) | Ads |
| **EasyPrivacy** | GPL-3.0+ or CC BY-SA 3.0+ [1] | 1.53 MB | 56,934 | 46 | 3 | 2.60 MB | 4 days; same repo | Trackers |
| **EasyList Italy** | GPL-3.0+ or CC BY-SA 3.0+ [1] | 0.19 MB | 1,157 | 3,055 | 22 (all `$popup`) | 0.08 MB | 1 day (rebuild); repo slow: about 35 commits in 2026, 2 in the last 30 d | Ads (Italian) |
| **uBlock filters (Ads)**, `filters.txt` plus its 10 `!#include`s | GPL-3.0 [2][3] | 2.50 MB | 6,703 | 17,365 (9,569 scriptlets) | 1,057 (599 network) | 0.56 MB | 5 days; 660 commits in 30 d | Ads, plus anti-adblock and fixes |
| **uBlock filters – Privacy** (plus `resource-abuse.txt`) | GPL-3.0 [2][3] | 0.20 MB | 1,508 | 374 | 293 | 0.08 MB | 7 days | Trackers (some ad-tech) |
| **uBlock filters – Unbreak** | GPL-3.0 [2][3] | 0.28 MB | 1,950 (1,283 `@@`, 218 `$badfilter`) | 623 | 126 (100 network) | 0.17 MB | 5 days | Exceptions for both |
| uBlock filters – Quick fixes | GPL-3.0 [2][3] | 0.08 MB | 105 | 261 | 43 | 0.01 MB | 8 hours (short-lived fixes) | Both |
| AdGuard Base (`2_without_easylist`, uBO build) | GPL-3.0 [4] | 4.45 MB | 24,965 | 32,181 | 201 (176 network) | 1.56 MB | 5 days; 2,210 commits in 30 d | Ads |
| AdGuard Tracking Protection (uBO build) | GPL-3.0 [4] | 17.4 MB | 501,507 | 787 | 8 | 26.5 MB | 5 days | Trackers (plus CNAME lists) |
| AdGuard Italian (filter 26) | GPL-3.0 [4] | 0.27 MB | 1,339 | 3,763 | 23 | 0.10 MB | 5 days; the `ItalianFilter` folder's first commits I found are from 2026-09 (about 26 since then) | Ads (Italian); 97% of EasyList Italy's rules are inside it |
| Peter Lowe's list (ABP format) | "McRae GPL": non-commercial, see below [5][6] | 0.07 MB | 3,579 (domains only) | 0 | 0 | 0.14 MB | header showed "Last modified" today; validity checked weekly [7] | Mixed: ads, trackers, malware |
| Brave Unbreak | MPL-2.0 [8] | 0.12 MB | 444 | 456 | 3 | 0.03 MB | 12 hours; 74 commits in 30 d | Exceptions (Brave-specific) |

## Details

### 1. Licences, and shipping inside an MIT APK on GitHub and F-Droid

**EasyList, EasyPrivacy and EasyList Italy.** The licence page [1] says:

> "dual licensed under the GNU General Public License version 3 of the License, or (at your option) any later version, and Creative Commons Attribution-ShareAlike 3.0 Unported, or (at your option) any later version. You may use and/or modify the files as permitted by either licence; if required, "The EasyList authors (https://easylist.to/)" should be attributed as the source of the material."

The page names EasyList, EasyPrivacy, EasyList Germany and EasyList Italy as covered. Other externally hosted subscriptions "may be available under other conditions".

- **Practical choice (interpretation):** distribute under CC BY-SA 3.0. Credit "The EasyList authors (https://easylist.to/)" and keep the upstream headers.
- **Share-alike** binds the list file and any modified version of it. It does not bind Prosa's code, which is a separate work.
- **Precedent:** an MPL-2.0 Android browser, goastian/midori-android, does exactly this. It ships `easylist.txt` and `easyprivacy.txt` snapshots with a NOTICE that cites CC BY-SA 3.0 [9]. I did not verify whether that app is on F-Droid.

**uBlock Origin's lists (uAssets).**
- **Licence:** GPL-3.0. This is confirmed by the repository's LICENSE file [2], by every list header ("License: https://github.com/uBlockOrigin/uAssets/blob/master/LICENSE"), and by uBO's own licence table [3].
- **Aggregate clause:** GPLv3 §5 says: "Inclusion of a covered work in an aggregate does not cause this License to apply to the other parts of the aggregate." An aggregate is a compilation of "separate and independent works … not combined with it such as to form a larger program."
- **Interpretation, not legal advice:** a text data file loaded by an MIT engine at runtime counts as an aggregate. Prosa's code stays MIT.
- **Obligations under that reading:** ship the GPL-3.0 text and the copyright notice.
- **Where the "source" is:**
  - If Prosa ships the text list, the list is its own source.
  - If Prosa ships only a pre-serialized engine (`.dat`), that is a "non-source form" (GPLv3 §6). The text lists must then be offered too. The simplest way is to keep them in the repository.
- **Precedent:** midori-android ships `ubo-ads.txt`, `ubo-privacy.txt` and `ubo-unbreak.txt` with a GPL-3.0 notice [9].

**AdGuard filters.** GPL-3.0, per the repository LICENSE [4] and the list headers. They are in the same position as uBO's lists.

**Peter Lowe's list.**
- **The licence text:** The uBO licence table [3] (a secondary source) lists it as "McRae GPL, non-commercial" and links to https://pgl.yoyo.org/license/. That page [6] says: "it is strictly forbidden to redistribute or use the work in any manner that could possibly be construed as making anybody any money … otherwise feel free to take "the work" and do what you like."
- **Uncertainty:** that licence "applies to any work containing a notice … saying it is uses the McRae General Public License". The ABP-format file I downloaded has no such notice and no licence line. The list's policy page [7] does not mention a licence. So whether the licence applies to this file is **not verified**. Either way there is no clear free licence.
- **F-Droid:** the Inclusion Policy [10] requires FLOSS. It accepts non-commercial licences only for "non-functional assets including artwork and fonts", and a filter list is functional. Interpretation: this list is not acceptable for F-Droid. A Fedora legal thread found by search reportedly reached the same conclusion; I did not read it.

**Brave lists.** MPL-2.0 [8]. adblock-rust itself is MPL-2.0 (README and Cargo.toml [11]). That is file-level copyleft and compatible with shipping inside an MIT app as a separate component.

**F-Droid specifics.**
- **Anti-features [12]:**
  - "Non-Free Assets" is defined as "non-libre media in things that are not code (e.g. images, sound, music, 3D-models, or video)". The common case given is a licence that "restricts commercial usage or making derivative works".
  - GPL and CC BY-SA are free licences, so I expect **no anti-feature flag** for EasyList, EasyPrivacy or uBO lists. This is a prediction, not verified with F-Droid.
  - A non-commercial list such as Peter Lowe's would plausibly fall under Non-Free Assets (it is "not code"), or be refused under the Inclusion Policy. Interpretation.
- **Inclusion Policy [10]:**
  - It forbids downloading executable binaries without opt-in consent. Prosa fetches nothing at runtime, so this does not apply.
  - Binaries must be built from source. That favours committing the **text lists** to the repository at each release tag and building any serialized engine during the Gradle build. A committed `.dat` would be a prebuilt binary blob that F-Droid reviewers may question (interpretation).

**Attribution to ship** (an About / licences screen plus a NOTICE file in the assets):
- EasyList: "The EasyList authors (https://easylist.to/)", with a link to CC BY-SA 3.0.
- uAssets: "uBlock Origin / uAssets contributors", with the GPL-3.0 text.
- If used: AdGuard, GPL-3.0; Brave, MPL-2.0.
- adblock-rust: MPL-2.0.

### 2. Network rules versus cosmetic rules

The counts are in the table.

**Network-heavy lists:**
- EasyList: 56k network vs 25k cosmetic.
- EasyPrivacy: 57k network vs 46 cosmetic.
- AdGuard Tracking: 501k network vs 0.8k cosmetic.
- Peter Lowe: 3.6k network vs 0 cosmetic.

**Cosmetic-heavy lists** (they will matter once cosmetic filtering lands):
- uBlock filters (Ads): 6.7k network vs 17k cosmetic. More than half of the cosmetic rules are `+js()` scriptlets.
- EasyList Italy: 1.2k network vs 3.1k cosmetic.
- AdGuard Base: 25k network vs 32k cosmetic.

With network rules only, EasyList Italy adds just 1,135 working network rules, such as `.it/adv/` paths and Italian ad servers. Its main value comes later, with cosmetic rules.

### 3. Update rhythm

The `Expires` headers are what the list authors ask clients to use: EasyList and EasyPrivacy 4 days, EasyList Italy 1 day, uBO 5–7 days (Quick fixes 8 hours), AdGuard 5 days, Brave Unbreak 12 hours.

Repository activity over the last 30 days, by GitHub API commit counts:

| Repository | Commits in 30 days | Note |
|---|---|---|
| easylist/easylist | 8,141 | how many are automated is not verified |
| AdguardTeam/AdguardFilters | 2,210 | |
| uBlockOrigin/uAssets | 660 | |
| brave/adblock-lists | 74 | |
| easylist/easylistitaly | 2 | about 35 in all of 2026; last 2026-11-24 |

The EasyList Italy file's "Last modified" is today, but that is the build time, not an edit. The Italian list is maintained slowly.

Since Prosa updates lists only with app releases, its lists will be weeks or months old. That ages well for domain rules, such as EasyList and EasyPrivacy third-party servers. It ages badly for uBO's site-specific fixes: Quick fixes expire after 8 hours, and many scriptlets chase changing sites. This is a reason to skip Quick fixes entirely.

### 4. Compatibility with adblock-rust

From the README [11]: adblock-rust supports "Network blocking, Cosmetic filtering, Resource replacements, Hosts syntax, uBlock Origin syntax extensions". The option parser (`src/filters/abstract_network.rs` [13]) accepts these network options:

- `domain`/`from`, `to`
- `badfilter`, `important`, `match-case`
- `third-party`/`3p`, `first-party`/`1p`
- `tag`
- `redirect`/`rewrite`, `redirect-rule`
- `csp`
- `removeparam` (but not regex removeparam)
- `generichide`/`ghide`, `document`/`doc`
- content types: `image`, `media`, `object`, `other`, `ping`/`beacon`, `script`, `stylesheet`/`css`, `subdocument`/`frame`, `xmlhttprequest`/`xhr`, `websocket`, `font`, `all`
- `method`

Anything else returns `UnrecognisedOption`.

**Measured with 0.13.6:**
- **EasyList:** all 2,766 `$popup` rules are rejected, plus 1 `csp` rule with a content type. Popups are not network requests, so this is harmless; a popup blocker would be a separate feature.
- **EasyPrivacy:** 3 failures out of 57k.
- **uBO lists:** these lose the most:
  - uBlock filters (Ads): 570 unrecognised options. Grepping the list's rules for these options finds `denyallow` 246, `popup` 116, `replace` 61, `header` 43, `urlskip` 27, `ipaddress` 14 and `uritransform` 12 (counts of rules that use them, so approximate).
  - 377 HTML-filtering rules (`##^`) are unsupported.
  - Some regex `removeparam` rules are unsupported.
  - uBO Privacy: 277 network failures, mostly `urlskip`.
  - Overall about 82–95% of each uBO list's network rules still parse.
- **AdGuard Tracking and Peter Lowe:** almost everything parses.

**Two build-time caveats for uBO lists:**
1. **`!#include` is not expanded.** adblock-rust treats lines starting with `!` as comments. The `filters.txt` on ublockorigin.github.io pulls in 10 files (`filters-general.txt`, `filters-2020…2026.txt`, `ubo-link-shorteners.txt`, `filters-mobile.txt`); `privacy.txt` pulls in `resource-abuse.txt`. **Use the pre-resolved `uAssetsCDN/filters/*.min.txt` files**, or resolve the includes at build time. I checked that `filters.min.txt` has 0 `!#include` lines and the same rule counts as my manually merged file.
2. **`!#if` is not evaluated.** The `.min.txt` files still contain the blocks: 301 in Ads, 22 in Privacy, 22 in Unbreak, 13 in Quick fixes. adblock-rust skips the `!#if`/`!#endif` lines as comments and **loads both branches**. The commonest conditions are `cap_html_filtering` (118), `env_safari` (46), `ext_ubol` (37), `env_mobile` (31) and `env_firefox` (28). A build step should evaluate these for "Android WebView/Chromium, mobile". I found no `!#if` handling in adblock-rust's `lists.rs` [13]. Whether Brave pre-processes them in its own pipeline is not verified.

**Redirect resources.** `redirect=` rules (for example uBO Privacy's `gpt.js` → `googletagservices_gpt.js` stub) need uBO's redirect resources, loaded with the `resource-assembler` feature [11]. Those resources are GPL-3.0 too. **Measured:** with no resources loaded, the probe in §5 still returned a block for the `gpt.js`, `outbrain.js` and `apstag.js` redirect rules, with `redirect = None`. So without resources the request is blocked outright, with no stub. Whether that breaks a given page was not tested. Shipping the resources, a GPL-3.0 asset, would give the stub behaviour.

**Size and speed.** Both recommended sets build a network engine of about 2.8–2.9 MB serialized. AdGuard Tracking alone would add 26.5 MB.

### 5. How cleanly the lists separate trackers from ads

**Domain overlap is tiny.** Counting `||domain^` blocking rules:
- EasyList: 50,096 domains.
- EasyPrivacy: 47,798 domains.
- Shared: **61**.

**Peter Lowe cannot be split.** Of its 3,579 domains, 575 are in EasyList, 1,029 in EasyPrivacy, and 1,987 in neither. Its own policy says it lists "ad servers … tracking servers … malware servers … anti-adblock servers" without categories [7]. uBO tags it "ads privacy security" [14].

**Probe.** I checked real script URLs with source page `https://www.repubblica.it/`. T = EasyPrivacy + uBO Privacy (± Unbreak); A = EasyList + uBO Ads + EasyList Italy.

| Request | T (trackers) | A (ads) |
|---|---|---|
| google-analytics.com/analytics.js | block | – |
| googletagmanager.com/gtag/js, /gtm.js | block | – |
| securepubads.g.doubleclick.net/tag/js/gpt.js (Google Ad Manager) | **block** (uBO Privacy, redirect stub) | block |
| pagead2.googlesyndication.com/…/adsbygoogle.js (AdSense) | – | block |
| c.amazon-adsystem.com/aax2/apstag.js | – (block if Unbreak is in T: Unbreak carries a redirect rule for it) | block |
| fastlane.rubiconproject.com (header bidding) | – | block |
| cdn.teads.tv | – | block |
| cdn.taboola.com loader | **block** (EasyPrivacy `\|\|taboola.com^$third-party`) | – |
| widgets.outbrain.com/outbrain.js | **block** (uBO Privacy) | – |
| static.criteo.net publishertag.js | **block** (EasyPrivacy `\|\|criteo.net^$third-party`) | – |
| scorecardresearch.com, imrworldwide.com (Nielsen/Audiweb), facebook fbevents.js | block | – |
| cdn.iubenda.com (consent banner) | – | – |

**What this means for Prosa's design:**
- Turning ads off for a site restores AdSense, Amazon, Rubicon and Teads.
- It does **not** restore Google Ad Manager (GPT), Taboola, Outbrain or Criteo. The trackers lists treat those as tracking.
- On a site whose ads come through GPT, Taboola, Outbrain or Criteo, "ads allowed" therefore still shows few or none of them. How many Italian sites use these was not measured.
- That is consistent with "trackers always blocked", but it should be a conscious choice (D3).

**Exceptions do not cross engines.**
- The `FilterSet` doc comment in `lists.rs` [13] says "all rules must be available when the `Engine` is first created". So `@@` and `$badfilter` rules work only inside the engine they are loaded into.
- **uBO Unbreak** has 1,283 `@@` rules and 218 `$badfilter` rules. Its exceptions mostly target tracker domains (googletagmanager.com 92, googleapis.com 41, doubleclick.net 36, adobedtm.com 28, google-analytics.com 26), but also ad domains.
- So Unbreak belongs in **both** engines, or the two engines must be chained.
- **Chaining is possible:**
  - adblock-rust has `Engine::check_network_request_subset(request, previously_matched_rule, force_check_exceptions)` [15]. It lets a second engine look for exceptions to a block found by the first.
  - Brave's `AdBlockEngineWrapper::ShouldStartRequest` chains its two engines this way: it passes `previously_matched_rule | fp_result.matched` and `previously_matched_exception` along [16].

**What Brave does.**
- **Catalog [17]:** Brave's list catalog separates components:
  - "Brave Default Adblock Filters": uBO filters with all `filters-20xx` files, uBO Badware, Resource abuse, Unbreak, Quick fixes and link shorteners, EasyList, URLhaus, and Brave's own Unbreak, Specific, Social, Android-specific and SugarCoat lists.
  - "Brave Default Privacy Filters": EasyPrivacy and uBO Privacy.
  - A separate "Brave First Party Adblock Filters", plus cookie-notice and mobile-app-promo lists.
  - "Italian website ad blocker" (EasyList Italy) is offered for `langs: ["it"]`. Whether it is turned on automatically for Italian locales is not verified.
- **brave-core [16]:** the engines are split **default vs additional** (plus first-party relaxation), not ads vs trackers.
- **User controls [18]:** a single per-site Shields switch, and one "third-party ads & trackers" protection with Standard and Aggressive levels. The Brave page I read does not mention a separate per-site ads/trackers control, and the brave-core wrapper code [16] has no ads-vs-trackers engine split.
- Which catalog component goes into which engine is not verified beyond the `first_party_protections` flags in the catalog.

**What uBlock Origin does.**
- `assets.json` [14] labels lists by group: `default` (all uBO lists), `ads` (EasyList, AdGuard Ads off), `privacy` (EasyPrivacy, AdGuard URL Tracking off), `multipurpose` (Peter Lowe), `regions` (EasyList Italy: `off: true` but `lang: "fur it lij sc"`).
- On first run `autoSelectRegionalFilterLists` enables lists whose language matches the browser [19]. So Italian users of uBO get EasyList Italy by default.
- The per-site controls are the power button (all filtering off for the site, "Trusted sites") and five switches: popups, large media, cosmetic filtering, remote fonts, scripting [20][21].
- uBO has **no per-site "ads off but trackers on"**.
- So Prosa's split goes beyond what either Brave or uBO offers. The lists support it at the domain level, with the caveats above.

### 6. Recommendation for an Italian audience

**Trackers engine (always on, no per-site exception):**
1. **EasyPrivacy.** It is the standard tracker list, with almost no cosmetic rules and 99.99% adblock-rust parse. It has international sections (`easyprivacy_*_international`) and covers the Nielsen, Audiweb, comScore, GA, GTM and Meta pixels seen above.
2. **uBlock filters – Privacy** (`uAssetsCDN/filters/privacy.min.txt`). It is small and adds `removeparam`/redirect privacy rules on top of EasyPrivacy; only 10 of its 160 plain domains overlap EasyPrivacy.
3. **(Recommended, D2) uBlock filters – Unbreak.** Trackers have no per-site escape hatch and lists age between releases, so the tracker set needs the exceptions that undo known breakage. Its `@@` rules mostly target tracker domains (tally in §5), and its 218 `$badfilter` rules disable over-broad rules (several are commented "To counter … in Peter Lowe's"). What specific breakage each exception fixes was not checked. Load only its `@@` and `$badfilter` lines here: its 453 blocking rules (293 with `redirect=`), such as Amazon `apstag.js`, are partly ad rules and would become always-on.

**Ads engine (on by default, off per site):**
1. **EasyList.**
2. **uBlock filters (Ads)** (`uAssetsCDN/filters/filters.min.txt`, with `!#if` resolved at build time). It is what uBO and Brave both ship by default and carries anti-adblock fixes. Its main value is cosmetic and scriptlet rules, which arrive later.
3. **EasyList Italy.** It is the Italian regional list that both uBO (auto-enabled by language) and Brave (offered for `it`) use. It adds few network rules today; its value is mainly in the cosmetic phase.
4. **uBlock filters – Unbreak** in full. Alternatively, chain the engines with `check_network_request_subset`. If they are chained, the single copy of the exceptions must live in the engine that is always consulted (trackers); otherwise they vanish on sites where ads are off.

**Excluded:**
- **Peter Lowe:** licence and no split.
- **AdGuard Tracking Protection:** size.
- **AdGuard Base:** not for a minimal set. It adds 4.45 MB and about 25k network rules; it is not a duplicate (605 of its 14,958 domains are in EasyList), so it is a candidate for later.
- **uBO Quick fixes:** an 8-hour lifetime is pointless for release-cadence lists.
- **Brave Unbreak:** tuned to Brave's own list mix.

## Open decisions for the maintainer

- **D1: accept GPL-3.0 data in the APK?** uBO's lists are GPL-3.0 only; EasyList is GPL or CC BY-SA.
  - Under the aggregate reading they can ship next to MIT code, with licence texts and the lists kept in the repository.
  - If GPL data is unwanted, the minimal fallback is EasyPrivacy (trackers) and EasyList + EasyList Italy (ads), all under CC BY-SA 3.0. That loses uBO's privacy extras and the Unbreak exceptions.
- **D2: how to use uBO Unbreak.** Either put its `@@`/`$badfilter` lines in the trackers engine and the whole list in the ads engine, or chain the engines with the exceptions in the trackers engine.
  - Chaining keeps one copy but costs one more lookup per request.
  - Two copies is simpler.
- **D3: what happens to ad-tech that EasyPrivacy and uBO Privacy classify as tracking?** That is GPT, Taboola, Outbrain and Criteo, still blocked when ads are allowed. Options:
  - Accept it.
  - Move those specific rules to the ads set with a build-time override (a local `$badfilter` in the trackers set plus the rule in the ads set).
- **D4: Italian list:** EasyList Italy or AdGuard Italian?
  - AdGuard Italian (GPL-3.0, folder commits observed from 2026-09) contains 4,077 of EasyList Italy's 4,212 distinct rules (97%) plus 995 more and is more actively edited.
  - EasyList Italy is what uBO and Brave use, and it has the dual CC BY-SA licence.
- **D5: ship text lists or a serialized engine?**
  - Text in the repository with the engine built at Gradle time is the simplest for F-Droid and GPL.
  - A serialized `.dat` is faster to load but version-locked to the adblock-rust build.

## Not verified

- Whether the McRae licence formally applies to the ABP-format Peter Lowe file, which carries no notice.
- What F-Droid reviewers would actually say. There is no fdroiddata precedent checked, and midori-android's F-Droid status is unknown.
- How many EasyList commits are automated.
- Whether Brave pre-processes `!#if`.
- Brave's mapping of catalog components to engines, and whether it auto-enables lists by locale.

# Citations

1. EasyList repository licences: https://easylist.to/pages/licence.html
2. uBlockOrigin/uAssets LICENSE (GPL-3.0): https://github.com/uBlockOrigin/uAssets/blob/master/LICENSE
3. uBlock Origin wiki, "Filter list licenses": https://github.com/uBlockOrigin/uBlock-issues/wiki/Filter-list-licenses
4. AdguardTeam/AdguardFilters LICENSE (GPL-3.0): https://github.com/AdguardTeam/AdguardFilters/blob/master/LICENSE ; filter metadata: https://filters.adtidy.org/extension/ublock/filters.json
5. Peter Lowe's list, ABP format: https://pgl.yoyo.org/adservers/serverlist.php?hostformat=adblockplus&showintro=1&mimetype=plaintext
6. McRae General Public License: https://pgl.yoyo.org/license/
7. Peter Lowe's list inclusion policy: https://pgl.yoyo.org/adservers/policy.php
8. brave/adblock-lists (MPL-2.0): https://github.com/brave/adblock-lists
9. goastian/midori-android, adblock NOTICE: https://github.com/goastian/midori-android/blob/main/app/src/main/assets/adblock/NOTICE.txt
10. F-Droid Inclusion Policy: https://f-droid.org/docs/Inclusion_Policy/
11. brave/adblock-rust README and Cargo.toml (MPL-2.0, v0.13.6): https://github.com/brave/adblock-rust
12. F-Droid Anti-Features: https://f-droid.org/docs/Anti-Features/
13. adblock-rust source, `src/filters/abstract_network.rs` and `src/lists.rs`: https://github.com/brave/adblock-rust/tree/master/src
14. uBlock Origin `assets/assets.json`: https://github.com/gorhill/uBlock/blob/master/assets/assets.json
15. adblock-rust `src/engine.rs` (`check_network_request_subset`): https://github.com/brave/adblock-rust/blob/master/src/engine.rs
16. brave-core `ad_block_engine_wrapper.cc`: https://github.com/brave/brave-core/blob/master/components/brave_shields/core/browser/ad_block_engine_wrapper.cc
17. Brave filter list catalog: https://github.com/brave/adblock-resources/blob/master/filter_lists/list_catalog.json
18. Brave Shields: https://brave.com/shields/
19. uBlock Origin `src/js/storage.js` (`autoSelectRegionalFilterLists`): https://github.com/gorhill/uBlock/blob/master/src/js/storage.js
20. uBlock Origin wiki, popup user interface: https://github.com/gorhill/uBlock/wiki/Quick-guide:-popup-user-interface
21. uBlock Origin wiki, per-site switches: https://github.com/gorhill/uBlock/wiki/Per-site-switches
22. List files measured (2026-12-06): https://easylist.to/easylist/easylist.txt , https://easylist.to/easylist/easyprivacy.txt , https://easylist-downloads.adblockplus.org/easylistitaly.txt , https://ublockorigin.github.io/uAssets/filters/filters.txt with its 10 `!#include`d files merged (2.50 MB; the pre-resolved https://ublockorigin.github.io/uAssetsCDN/filters/filters.min.txt is 1.94 MB with the same rule counts), …/uAssets/filters/privacy.txt + resource-abuse.txt , …/unbreak.txt , …/quick-fixes.txt , https://filters.adtidy.org/extension/ublock/filters/2_without_easylist.txt , …/3.txt , …/26.txt
