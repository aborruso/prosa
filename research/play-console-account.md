---
type: Research
title: What Play Console asks of a new developer account, personal or organization
description: Fee, identity and address checks, D-U-N-S, what the store shows publicly, timing and the closed-test rule for a new Play Console account opened with an ondata.it Google account.
tags: [play-store, play-console, d-u-n-s, research]
timestamp: 2026-12-09
---

# Verdict

Research for #293, part of the map #292. Every claim is labelled:

- **Documented**: a Google help page (or Dun & Bradstreet's page, for D-U-N-S) says it. Read on 2026-12-09.
- **Inferred**: follows from documented facts, but no page says it outright.
- **Not confirmed**: no primary source found.

| | Personal account | Organization account (onData) |
|---|---|---|
| Fee | US$25, one-time (documented) | Same (documented) |
| Identity | Government photo ID, plus proof of address dated in the last 90 days, matching the Google payments profile (documented) | D-U-N-S number, official organization document, government photo ID of an authorized representative, website verification through Search Console (documented) |
| D-U-N-S | Not needed | Required. Free from Dun & Bradstreet, "can take up to 30 days" (documented) |
| Public on Google Play | Legal name, country, developer email. Full address too if you monetize. Phone and address too if you declare as a **trader** in the EEA/UK (documented) | Legal name, D-U-N-S number, legal address, developer email, developer phone (documented) |
| Closed test before production | **Yes**: at least 12 testers opted in continuously for 14 days (documented, accounts created after 2023-11-13) | **No** (inferred: every Google page and the announcement scope the rule to personal accounts only; none says "organizations are exempt") |
| Workspace vs gmail.com | No difference in any Play Console page read | Same; an email on the organization's domain is what Google asks for the contact email (documented) |

Short version: a **personal** account on andrea.borruso@ondata.it is quick (fee, ID, proof of address) but shows Andrea Borruso's legal name and costs at least 14 days of closed testing with 12 testers. An **organization** account shows onData's legal name, address, phone and D-U-N-S, skips the closed test, but first needs a D-U-N-S number (up to 30 days) whose name and address match the Google payments profile exactly, an organization document accepted for Italy, and a verified website.

# 1. Fee and sign-up

- "There is a US$25 one-time registration fee." Mastercard, Visa, American Express; "Google Play does not accept prepaid cards." You must be 18 or older. Google may ask for "a valid government ID and a credit card, both issued under your legal name"; if information is invalid, the fee is not refunded. (Documented, [1])
- Steps: sign up with a Google Account, accept the Developer Distribution Agreement, pay, choose personal or organization, verify identity, and, for personal accounts only, meet the app testing and device verification requirements. (Documented, [1])
- Choosing the type: personal is for "personal use" (students, hobbyists); organization is for commercial, industrial, professional or governmental activities, and is mandatory only for financial, health, `VpnService` and government apps. Both "have access to the same core functionality". (Documented, [2]) Neither page says where a non-profit association belongs; Prosa falls in none of the mandatory categories, so the choice is onData's. (Inferred)

# 2. Identity and address verification

## Personal

- Required: developer name (free, may differ from the legal name), legal name and address from the Google payments profile, contact email and phone, developer email, trader status in the EEA/UK. Contact email, contact phone and developer email are verified with a one-time password. (Documented, [3])
- Italy: a government photo ID issued in the EEA or Switzerland (passport, national ID card, driving licence, residence permit), and proof of address (utility bill, insurance, bank or credit card statement, or a photo ID showing the address) "issued within the last 90 days". Name and address must match the payments profile exactly. (Documented, [5])

## Organization

- Required: developer name; from the Google payments profile, D-U-N-S number, organization name and address; an official organization phone number (not shown, used for verification; "the public business phone number found on your website or within registries such as Dun & Bradstreet"); organization website; contact name, email and phone; developer email and developer phone; trader status. (Documented, [3])
- "You can't create an organization developer account without a valid D-U-N-S number." The payments profile name and address "must exactly match the details in your Dun & Bradstreet profile". (Documented, [3])
- Documents: D-U-N-S, an official government identity document and an official organization document. (Documented, [4]) For Italy, the accepted organization documents are "Certificate of incorporation or registration", "Extract from commercial register" or "VAT registration certificate"; the representative's photo ID can be from any country. (Documented, [5]) The Italy page names nothing specific to associations (statuto, atto costitutivo, codice fiscale certificate, RUNTS registration). Whether onData's papers qualify as a "certificate of registration" is **not confirmed**; if onData has a partita IVA, the VAT registration certificate is a listed option (inferred).
- Website: organization accounts must prove they own their website by associating it in Google Search Console with the developer account; approval is automatic if the same Google account owns the Search Console property. (Documented, via Google's search summary of [4] and the Android Developer Console help page [10]; the "Verify your website" article itself was not read.)
- Contact email: "The contact email address for an organization or business account should not be generic or a personal email address. Make sure to use an email address associated with your organization." (Documented, [6]) An ondata.it address satisfies this.

# 3. D-U-N-S for an Italian association

- Free: "Applying for a D-U-N-S number through Dun & Bradstreet is a completely free process. Be aware of third-party services that may attempt to charge high administrative fees." Check first whether onData already has one. (Documented, [3], [4])
- Google's page links to `https://www.dnb.com/duns/get-a-duns.html` and `https://service.dnb.com/` (read from the page source). D&B: "There is no cost to request and receive a D-U-N-S Number"; "In most cases, you'll receive your number within 30 business days", or eight with a paid expedite; it offers an "International-based business" path but gives no detail for Italy and does not mention non-profits or associations. (Documented, [7])
- Google: "This process can take up to 30 days." (Documented, [3])
- How an Italian association specifically gets one (which D&B partner handles Italy, whether an association without a Registro Imprese entry is accepted, which documents D&B wants): **not confirmed**. A secondary source names CRIBIS as D&B's Italian partner; not checked on a primary source. If D&B does not cover the case, Google says to contact Play support for an alternative verification method before creating the account. (Documented, [3])
- The payments profile must then use exactly the name and address of the D&B record. (Documented, [3])

# 4. What Google Play shows publicly

- Personal: "Google displays your legal name, your country (based on your legal address)" and the developer email. "If you monetize on Google Play, Google displays your full address." "In certain regions, you must provide additional information that may appear on Google Play, such as your phone number or full address." (Documented, [3])
- Organization: "To help improve transparency and user safety, Google displays your legal name, D-U-N-S number, legal address, developer email address, and developer phone number on Google Play." (Documented, [3])
- Trader status (EEA/UK consumer law): every account must declare trader or non-trader; new accounts "immediately upon account creation". A trader is "any natural or legal person acting for purposes relating to their trade, business, craft or profession"; a "personal hobby or other non-commercial activity" is "unlikely" to be a trader. "If you have an individual account and are a trader, a phone number and address will now be displayed." From 2027-03-01, traders' D-U-N-S appears in "App support" and their name replaces Google in "Offered by" in the EEA/UK. Non-traders get a notice that consumer-protection rights "do not apply". Google does not decide for you and points to legal advice. (Documented, [8]) Prosa is free, without ads or purchases; whether onData is a trader for it is onData's call (not confirmed).
- The developer name is free text for both types; the legal name is shown anyway. (Documented, [3])

# 5. Timing

| Step | Time | Label |
|---|---|---|
| D-U-N-S from D&B | "up to 30 days" (Google); "within 30 business days" (D&B) | Documented [3], [7] |
| Payment method verification (only when monetizing) | "can take up to five days" | Documented [3] |
| Identity verification itself | No figure on any page read | Not confirmed |
| Closed test (personal only) | at least 14 days, then Google reviews the production access application | Documented [9]; review time not confirmed |

"You must verify your developer account before you can submit apps for consideration on Google Play." (Documented, [4])

# 6. Closed test before production

- "Google Play requires personal developer accounts created after November 13, 2023, to test their apps before those apps are eligible for distribution": "a minimum of 12 testers who have been opted in continuously for at least 14 days". "If a tester opts out and opts back in later, the 14 days must be consecutive"; testers who leave before 14 days do not count. (Documented, [9])
- The original announcement (2023-11-09) speaks of "newly created personal Play Console accounts"; its 2024-12-11 update lowered the count from 20 to 12 "for personal developer accounts". (Documented, [11])
- Organization accounts: no Google page states an exemption in so many words, but every official statement scopes the rule to personal accounts, and the sign-up steps list testing as "personal accounts only". (Inferred from [1], [9], [11]) A Play community guide (not Google documentation) says organization accounts are not affected. A new personal account created now (2026-12) is covered.

# 7. Google Workspace domain vs gmail.com

- None of the Play Console help pages read ([1] to [6], [8], [9]) distinguishes a Workspace account from a gmail.com one; [1] asks only for "an active Google Account". (Documented absence)
- On the Workspace side, Google Play Console has appeared as an "additional Google service" that a Workspace admin can turn on or off per organizational unit; whether it currently appears in that list is uncertain (the search summary saw it in one version of the page, not the other). If ondata.it has additional services restricted, the admin may need to turn on Play Console for Andrea's account. (Not confirmed, [12])
- For an organization account, an email on the organization's own domain is what Google asks for ([6]); a community answer adds that matching the website's domain reduces verification steps (not confirmed).

# Not answered here

- Whether D&B Italy accepts an association not in the Registro Imprese, and how long it actually takes for Italy.
- Which onData document Google accepts as the "organization document".
- How long Google's identity check takes.
- Whether onData should declare as a trader.

# Citations

All read on 2026-12-09. No Google help page carries a "last updated" date; the dates below are the pages' own where they have one.

1. Get started with Play Console. https://support.google.com/googleplay/android-developer/answer/6112435?hl=en
2. Choose a developer account type. https://support.google.com/googleplay/android-developer/answer/13634885?hl=en
3. Required information to create a Play Console developer account. https://support.google.com/googleplay/android-developer/answer/13628312?hl=en
4. Verify your developer identity information. https://support.google.com/googleplay/android-developer/answer/10841920?hl=en
5. Google Play Developer Verification: Required documents by country and region, Italy. https://support.google.com/googleplay/android-developer/answer/15633622?hl=en&co=GENIE.CountryCode%3DIT
6. Contact information requirements for developer accounts. https://support.google.com/googleplay/android-developer/answer/10840893?hl=en
7. Dun & Bradstreet, Get a D-U-N-S Number. https://www.dnb.com/duns/get-a-duns.html
8. Trader status declaration. https://support.google.com/googleplay/android-developer/answer/17594752?hl=en
9. App testing requirements for new personal developer accounts. https://support.google.com/googleplay/android-developer/answer/14151465?hl=en
10. Verify your Android developer identity information (Android Developer Console Help). https://support.google.com/android-developer-console/answer/16641416?hl=en
11. Android Developers Blog, "Ensuring high-quality apps on Google Play", 2023-11-09, updated 2024-12-11. https://android-developers.googleblog.com/2023/11/ensuring-high-quality-apps-on-google-play.html
12. Google Workspace Admin Help, Turn on or off additional Google services. https://support.google.com/a/answer/181865?hl=en
