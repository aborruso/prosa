# Does F-Droid accept io.github.aborruso.prosa from a repository under ondata? (issue #267)

Researched 2026-12-08. Sources were read on that date: F-Droid's Inclusion Policy at fdroid-website commit `07ad8ebe` (2026-12-01), fdroiddata `master` at commit `9d881c9c` (2026-12-08), and the GitLab API for fdroiddata history and merge requests. GitHub account types come from `gh api users/<name> --jq .type`. "Interpretation" marks reasoning that is mine, not a source's.

## Short answer

**Yes. No written rule ties the application ID to the account that hosts the source, and fdroiddata already holds apps in exactly this situation.**

1. **Rule:** the policy *advises* an ID that stems from a domain the developer owns. It does not *require* it, and it says nothing about where the source lives [1]. fdroiddata's CONTRIBUTING and the Build Metadata Reference say nothing on the subject either [2][3].
2. **Precedent:** Key Mapper (`io.github.sds100.keymapper`) moved from the user `sds100` to the organization `keymapperorg`. fdroiddata updated its URLs and kept the ID [4]. GlucoWatch (`io.github.antonkulaga.glucowatch`) went in in October 2026 from the organization `GlucoseDAO`, with `Binaries` and `AllowedAPKSigningKeys`, which is the same reproducible-build setup Prosa plans [5].
3. **Moving an app that is already listed:** you edit `SourceCode`, `IssueTracker`, `Repo` (and `Binaries`, `Changelog`) in the metadata file, through a merge request. Key Mapper and Yggdrasil were both handled this way [4][6]. This does not affect Prosa: it is not on F-Droid yet, and the recipe will start with the `ondata` addresses.

## 1. Does F-Droid require the ID to match the host?

The Inclusion Policy, section "Build & Verification Workflow" [1]:

> * __Unique ID:__ All applications must have their own distinct Android "Application ID".
> * __Your domain:__ It is advised to use an Application ID that stems from a domain name owned by the developer.
> * __Forks:__ Forked applications need to obtain a fresh Android ID that differs from the original application [...]

And under "Security & Legal Compliance", item 3 [1]:

> Any application with a duplicate android application ID matching another domain name will receive automatic rejection.

- "Advised" is a recommendation, not a requirement. The policy speaks of the *developer's* domain, and says nothing about the account or organization that hosts the repository.
- Interpretation: `io.github.aborruso` stems from `aborruso.github.io`, which belongs to Andrea Borruso, and Andrea stays the developer and `AuthorName` (map #264). The ID is not a duplicate, Prosa is not a fork, and the ID does not claim anyone else's domain. So neither the advice nor the rejection rule is triggered, even after the repository moves to `ondata`.
- fdroiddata's `CONTRIBUTING.md` only says how the metadata file is named, `<application_id>.yml` [2]. A grep of the raw file for `domain`, `namespace`, `io.github` and `owner` finds nothing.
- The Build Metadata Reference says files are "named as the "package name"". It asks that a git `Repo` be public, use `https://` and need no authentication [3]. The same grep finds nothing that links the ID to the repository owner.
- A forum answer agrees. To someone who thought the policy demanded an `io.github..` ID, Licaon_Kter replied: "You can use any appID, but make it unique, so it's not used by any other app on other app stores." [7] The forum page shows no staff badge. He does author fdroiddata commits (e.g. `c4dcb04f` [6]) and merged MR !10474 [9]. He is not quoting written policy.

## 2. Precedent in fdroiddata

I compared, for every `metadata/io.github.*.yml` on `master`, the user in the ID with the owner in `Repo`. Most mismatches are spelling only (hyphens, underscores, a different case). Below are the ones where I checked with `gh api` that the two accounts differ and the host is an Organization. Each line was traced to the commit that wrote it (GitLab blame API), and each commit to its merge request.

| Metadata file | ID user (GitHub type) | `Repo` line | Since | How |
|---|---|---|---|---|
| `io.github.sds100.keymapper.yml` | sds100 (User) | `Repo: https://github.com/keymapperorg/KeyMapper` | 2022-02-06, `39b0a6c5`, MR !10559 "Misc fixes", merged by linsui | **Moved after inclusion** |
| `io.github.antonkulaga.glucowatch.yml` | antonkulaga (User) | `Repo: https://github.com/GlucoseDAO/glucowatch.git` (GlucoseDAO: Organization) | 2026-10-31, `13a09e52`, MR !49882, merged by linsui | New app, already under an org |
| `io.github.deweyreed.timer.other.yml` | deweyreed (User) | `Repo: https://github.com/timer-machine/timer-machine-android` (Organization) | 2023-04-01, `72aec01d`, MR !12798, merged by linsui | New app, already under an org |
| `io.github.yawnoc.strokeinput.yml` | yawnoc (User) | `Repo: https://github.com/stroke-input/stroke-input-android` (Organization) | 2022-01-26, `14513b81`, MR !10474, merged by licaon-kter | New app, already under an org |

### Key Mapper: the same move Prosa will make

The diff of `39b0a6c5` on `metadata/io.github.sds100.keymapper.yml` [4]:

```diff
-SourceCode: https://github.com/sds100/KeyMapper
-IssueTracker: https://github.com/sds100/KeyMapper/issues
+AuthorName: sds100
+AuthorEmail: developer.sds100@gmail.com
+SourceCode: https://github.com/keymapperorg/KeyMapper
+IssueTracker: https://github.com/keymapperorg/KeyMapper/issues
-Repo: https://github.com/sds100/KeyMapper
+Repo: https://github.com/keymapperorg/KeyMapper
```

This matches Prosa's plan: the ID names a person, the person stays `AuthorName`, and the source moves to an organization. The file name, and so the app, stayed the same.

### GlucoWatch: the same setup as Prosa's recipe

`io.github.antonkulaga.glucowatch.yml` has `AuthorName: Anton Kulaga, Livia Zaharia`, `Binaries: https://github.com/GlucoseDAO/glucowatch/releases/download/v%v/glucowatch-%v.apk` and an `AllowedAPKSigningKeys` entry [5]. In other words, F-Droid ships the developer's own signature, from an organization's repository, under a personal `io.github` ID. `io.github.deweyreed.timer.other.yml` also has `AllowedAPKSigningKeys`.

## 3. Changing the owner of an existing recipe

No F-Droid page describes this procedure. In practice, per the fdroiddata history:

- **Key Mapper (2022):** a maintainer's "Misc fixes" MR changed `SourceCode`, `IssueTracker`, `Changelog` and `Repo` to the org, and kept the ID [4].
- **Yggdrasil (2021), `c4dcb04f` "Yggdrasil update repo, af" by Licaon_Kter:** `Repo` changed from `yggdrasil-network/yggdrasil-android` to `yggdrasil-network/crispa-android`, with the ID `io.github.chronosx88.yggdrasil` kept [6]. The old `MaintainerNotes` explain why: "Upstream git was replaced with a different app (different appid, version codes, commits)". So the ID, not the URL, is what identifies the app.
- **Forum, 2023:** asked about a repository rename, a forum user (no badge shown, role unverified) replied that GitHub redirects old links, but "you should still update the F-Droid metadata for it however", meaning the app's file in fdroiddata [8].

None of this applies to Prosa: the transfer happens before the submission, so `docs/fdroid.md`'s recipe goes in with the `ondata` addresses from the start.

## Not confirmed from a primary source

- **What reviewers said.** The GitLab API refuses to return merge request comments without logging in (HTTP 401), and the web page of MR !49882 shows none. So I could not read whether any reviewer remarked on the ID and the organization differing. That these MRs were merged is confirmed; what was discussed in them is not.
- **The roles of linsui and Licaon_Kter.** They merge MRs in fdroiddata (the `merged_by` field), so they have maintainer rights there. I did not find a page that lists them as team members.
- **Whether `keymapperorg` existed before 2022.** The diff shows when fdroiddata changed, not when GitHub moved the repository.
- **Automatic rejection.** Interpretation only: Prosa's ID duplicates no app and matches no other domain, so the rule does not apply. No reviewer has said so for Prosa.

## Citations

1. F-Droid, Inclusion Policy. https://f-droid.org/docs/Inclusion_Policy/ ; source `_docs/Inclusion_Policy.md` at fdroid-website commit `07ad8ebe`: https://gitlab.com/fdroid/fdroid-website/-/blob/07ad8ebec6f0c8cc119d957a3f3912d9e6fb7d7d/_docs/Inclusion_Policy.md
2. fdroiddata, `CONTRIBUTING.md`. https://gitlab.com/fdroid/fdroiddata/-/blob/master/CONTRIBUTING.md
3. F-Droid, Build Metadata Reference. https://f-droid.org/docs/Build_Metadata_Reference/ (source `_docs/Build_Metadata_Reference.md` in fdroid-website)
4. fdroiddata commit `39b0a6c5` "misc fixes", MR !10559. https://gitlab.com/fdroid/fdroiddata/-/commit/39b0a6c510a944532e187f92f2abca4bed690d2e ; https://gitlab.com/fdroid/fdroiddata/-/merge_requests/10559 ; current file: https://gitlab.com/fdroid/fdroiddata/-/blob/9d881c9c103af3a4764ae65ef369cba1fe6e64cb/metadata/io.github.sds100.keymapper.yml
5. fdroiddata `metadata/io.github.antonkulaga.glucowatch.yml`, commit `13a09e52`, MR !49882. https://gitlab.com/fdroid/fdroiddata/-/blob/9d881c9c103af3a4764ae65ef369cba1fe6e64cb/metadata/io.github.antonkulaga.glucowatch.yml ; https://gitlab.com/fdroid/fdroiddata/-/merge_requests/49882
6. fdroiddata commit `c4dcb04f` "Yggdrasil update repo, af". https://gitlab.com/fdroid/fdroiddata/-/commit/c4dcb04f6de8604526c3a0082468bce7ce5a93f6
7. F-Droid Forum, "Do I need to change the app ID to upload my app to F-Droid?" (2022-08-24). https://forum.f-droid.org/t/do-i-need-to-change-the-app-id-to-upload-my-app-to-f-droid/19424
8. F-Droid Forum, "Changing the app repository name, what else do I need to do?" (2023-10-07). https://forum.f-droid.org/t/changing-the-app-repository-name-what-else-do-i-need-to-do/23810
9. fdroiddata MR !12798 (timer.other) and MR !10474 (Stroke Input). https://gitlab.com/fdroid/fdroiddata/-/merge_requests/12798 ; https://gitlab.com/fdroid/fdroiddata/-/merge_requests/10474
