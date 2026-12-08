---
type: Research
title: What GitHub does on transfer that its docs leave out
description: Release asset URLs, artifact attestations, Actions variables and environments, and the Pages site when aborruso/prosa moves to ondata/prosa.
tags: [github, transfer, attestations, pages, actions, research]
timestamp: 2026-12-08
---

# Verdict

Research for #266, part of the map #264. Every claim carries one of these labels:

- **Documented**: a GitHub doc says it.
- **Source**: read in the `gh` source code at tag v2.102.0, the installed version.
- **Observed**: seen today, 2026-12-08, on live GitHub. No repository was transferred or created.
- **Not confirmed**: no primary source found.

| Question | Answer |
|---|---|
| 1. Old release asset URLs | **They keep working** through a 301 to the new owner (observed). No GitHub doc says so. |
| 2. `gh attestation verify` on APKs built before the move | **Verification goes by name, not by repository ID** (source). APKs attested before the move verify only with `-R aborruso/prosa` or `--owner aborruso`. Every `ondata` form fails, `--signer-repo` included (observed). APKs built after the move use `-R ondata/prosa`. |
| 3. Actions variables, environments, protection rules | **Not confirmed.** No GitHub doc says whether they move. Prosa has no variables and one environment with one rule, so at worst one rule has to be added again. |
| 4. Org project site | **Served at `https://ondata.github.io/prosa/`** with the same Actions workflow and nothing else to set up at the org (documented and observed). Whether the Pages setting and the `github-pages` environment survive the transfer is **not confirmed**: check both on the day. |

**This changes the map's draft checklist.** It says to put `gh attestation verify ... -R ondata/prosa` in the release notes template and in `docs/workflow.md`. That command fails for every APK up to the last one built before the move. The docs need two commands, split by version (see [question 2](#2-gh-attestation-verify-after-the-move)).

# 1. Release asset URLs after the move

**Observed.** `astral-sh/ruff` was transferred from `charliermarsh/ruff`, and `gh api repos/charliermarsh/ruff` answers `astral-sh/ruff`. A download from the old owner gets a redirect chain:

```
https://github.com/charliermarsh/ruff/releases/download/v0.1.0/ruff-aarch64-apple-darwin.tar.gz
  301 → https://github.com/astral-sh/ruff/releases/download/v0.1.0/ruff-aarch64-apple-darwin.tar.gz
  302 → https://release-assets.githubusercontent.com/...   (signed URL)
  200, Content-Length 5846844
```

The path after the repository name is kept. So `https://github.com/aborruso/prosa/releases/download/v0.12.1/Prosa-0.12.1.apk` should answer with a 301 to `ondata/prosa`. It goes on working only as long as the repository redirect lasts: until someone creates a new `aborruso/prosa` [1].

**What the sources say:**

- The transfer docs say "all links to the previous repository location are automatically redirected" [1]. They do not name release assets.
- GitHub's 2015 API notice on repository redirects covers renames and transfers ("the owner transfers the repository to a new owner"). It says redirects answer with "either a `301` or `307`" [2]. The same rule covers the API, see question 2.
- Community discussion #22669 [3] has a user (Jan 2023, not staff) who tested release assets under the old name: "This redirection applies not just to `git`, but to release assets as well." Another user (Feb 2018) quotes a GitHub staff reply: "We keep redirects for moved and renamed repos indefinitely, but new repos take priority over redirects." That is a staff statement passed on by a user, not a doc.

**Caveat.** A client that does not follow redirects gets the 301 and no file. Browsers, `curl -L` and `gh` follow redirects. For F-Droid's `Binaries`, the map already plans to switch to the new address.

# 2. `gh attestation verify` after the move

## What the certificate holds

Observed, on `Prosa-0.12.1.apk` (sha256 `9210c5d0…f03bf`):

```json
{
  "subjectAlternativeName":  "https://github.com/aborruso/prosa/.github/workflows/apk.yml@refs/tags/v0.12.1",
  "sourceRepositoryURI":     "https://github.com/aborruso/prosa",
  "sourceRepositoryOwnerURI":"https://github.com/aborruso",
  "sourceRepositoryIdentifier":      "1483808887",
  "sourceRepositoryOwnerIdentifier": "30607"
}
```

The certificate holds the repository ID too, but `gh` does not check it.

## How gh matches it: by name

Source, `cli/cli` at v2.102.0:

- `pkg/cmd/attestation/verify/policy.go` [4]:
  - Line 103: with `-R`, the expected SAN is the regex `(?i)^https://github.com/<OWNER>/<REPO>/`.
  - Line 122: `SourceRepositoryURI` must be `https://github.com/<-R value>`.
  - Line 126: `SourceRepositoryOwnerURI` must be `https://github.com/<owner>`. The owner is the part of `-R` before the slash, or else `--owner`. This check always applies, also when `--signer-repo` or `--signer-workflow` replaces the SAN check (lines 90–99).
- `pkg/cmd/attestation/verification/extensions.go` [5], lines 44 and 49: both URIs are compared as strings with `strings.EqualFold`, which ignores case. No code compares `SourceRepositoryIdentifier` or `SourceRepositoryOwnerIdentifier`.

So an APK attested in `aborruso/prosa` carries `aborruso` forever, and only a policy that names `aborruso` accepts it.

## Tested offline on 0.12.1

Observed. `gh attestation download` saved the bundle, then each form below ran with `gh attestation verify Prosa-0.12.1.apk --bundle <file>`:

| Options | Result |
|---|---|
| `-R aborruso/prosa` | passes |
| `--owner aborruso` | passes |
| `-R ondata/prosa` | fails (`verifying with issuer "sigstore.dev"`: SAN mismatch) |
| `--owner ondata` | fails (same) |
| `-R ondata/prosa --signer-repo aborruso/prosa` | fails: `expected SourceRepositoryOwnerURI to be https://github.com/ondata, got https://github.com/aborruso` |
| `--owner ondata --signer-repo aborruso/prosa` | fails (same) |

No single command verifies both the old and the new APKs.

## Fetching attestations under the old name

Without `--bundle`, `gh` fetches the attestations from `GET repos/<owner>/<repo>/attestations/<digest>` (`api/client.go` line 117 [6]). After the move, `-R aborruso/prosa` asks under the old name.

**Observed** on ruff, a repository transferred long ago:

- `gh api repos/charliermarsh/ruff/attestations/<digest of a 0.17.6 asset>` answers 200 with the same 2 attestations as `astral-sh/ruff`. The API follows the repository redirect.
- `gh attestation verify <asset> -R charliermarsh/ruff` gets past the fetch, then fails on the policy (exit 1, the same SAN error as above). The ruff asset was attested after its move, so its certificate names `astral-sh`.
- The control `-R astral-sh/ruff` passes (exit 0). A repository that does not exist gives `HTTP 404` at the fetch.

Each attestation record in the API carries `repository_id`. For Prosa it is `1483808887`, the same as `gh api repos/aborruso/prosa -q .id`. That suggests attestations are stored by repository ID and stay with the repository on transfer.

**Not confirmed.** I found no example where attestations made before a transfer are fetched afterwards, and no doc on attestations and transfers. With `--bundle`, verification does not use the API at all (observed above), so a saved bundle would not depend on the redirect.

## What the docs should say after the move

- APKs up to the last release built in `aborruso/prosa`: `gh attestation verify Prosa-<v>.apk -R aborruso/prosa`.
- APKs built in `ondata/prosa`: `gh attestation verify Prosa-<v>.apk -R ondata/prosa`.

Do not create a new `aborruso/prosa` afterwards. It would break the redirect [1]. Its workflows could also issue certificates that match `-R aborruso/prosa`, because the check goes by name.

**Related, documented:** "Repository renames and transfers after July 15, 2026 also move to the immutable subject format" of the Actions OIDC `sub` claim [7]. This matters for cloud logins that trust a `sub` value. Prosa has none. I found no source saying it changes the attestation certificates, whose SAN comes from the workflow reference.

# 3. Actions variables, environments and protection rules

**Not confirmed.** The transfer docs name what moves (issues, pull requests, wiki, stars, watchers) and what "remain[s] associated" (webhooks, services, secrets, deploy keys). Variables and environments are not on either list [1]. The environments doc does not mention transfers either [8]. I found no changelog entry or staff answer that settles it.

**What Prosa has, observed through the API:**

| Item | Value |
|---|---|
| Repository variables | 0 |
| Repository secrets | `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD` (they "remain associated" [1]) |
| Environments | `github-pages` only |
| `github-pages` protection rules | one deployment branch policy: branch `main` (custom branch policies) |
| `github-pages` variables / secrets | 0 / 0 |

So the worst case is small. The environments doc says: "Running a workflow that references an environment that does not exist will create an environment with the referenced name" [8]. If `github-pages` did not survive, the first run of `pages.yml` would create it again, without the `main` branch policy. That policy would have to be added again by hand. On a public repository the plan does not matter: "Users with GitHub Free plans can only configure environments for public repositories" [8]. onData is on the Team plan (observed).

**Check on the day:**

```sh
gh api repos/ondata/prosa/environments -q '.environments[].name'
gh api repos/ondata/prosa/environments/github-pages/deployment-branch-policies -q '.branch_policies[].name'   # expect: main
gh secret list -R ondata/prosa                                                                                 # expect the two keystore secrets
```

# 4. The project site under onData

**Served at `ondata.github.io/prosa/`, documented and observed.**

- A project site's default address is `http(s)://<owner>.github.io/<repositoryname>` [9].
- Project sites take the custom domain of the owner's user or organization site, if it has one [10]. onData's org site has `cname: null` (observed, `gh api repos/ondata/ondata.github.io/pages`), so `ondata/prosa` is served at `https://ondata.github.io/prosa/`.
- onData already serves Actions-built project sites this way: `ckan-mcp-server`, `istat_mcp_server`, `normattiva_2_md` and others have `build_type: workflow` and no cname. `https://ondata.github.io/ckan-mcp-server/` answers 200. Its repository has a `github-pages` environment with a branch policy, like Prosa's (observed).
- The org allows members to publish public Pages: `members_can_create_public_pages: true` (observed).

**Not confirmed: whether anything must be enabled again after the transfer.** GitHub's docs say only that the Pages site is not redirected [1]. They do not say whether the Pages setting (Source: GitHub Actions) or the `github-pages` environment comes along.

Community discussion #51286 [11] quotes a transfer email that lists "Any existing Pages" among the features the new owner loses. That list matches what the docs describe for a private repository moving to a Free account [1]. Prosa is public and onData is on Team, so it should not apply. It is a user's post, not a doc.

**Not verified: onData's Actions policy.** `gh api orgs/ondata/actions/permissions` answers 403 (the token lacks `admin:org`). If the org allows only some actions, `Swatinem/rust-cache@v2` in `apk.yml` is the one third-party action at risk. The others are all `actions/*`.

**Check on the day, after the transfer:**

```sh
gh api repos/ondata/prosa/pages -q '{build_type, html_url}'   # expect: workflow, https://ondata.github.io/prosa/
gh workflow run pages.yml -R ondata/prosa                     # then open https://ondata.github.io/prosa/
```

If `pages` answers 404, set Settings → Pages → Source: GitHub Actions, then run the workflow. If the org's Actions policy blocks `Swatinem/rust-cache`, the APK workflow fails at that step. An org owner can allow it in the org's Actions settings.

# Citations

1. GitHub Docs, [Transferring a repository](https://docs.github.com/en/repositories/creating-and-managing-repositories/transferring-a-repository)
2. GitHub Developer changelog, [Preview repository redirects](https://developer.github.com/changes/2015-04-17-preview-repository-redirects) (2015-04-17)
3. GitHub Community, [How long does github forward renamed/moved repos? #22669](https://github.com/orgs/community/discussions/22669)
4. cli/cli v2.102.0, [`pkg/cmd/attestation/verify/policy.go`](https://github.com/cli/cli/blob/v2.102.0/pkg/cmd/attestation/verify/policy.go#L61-L126)
5. cli/cli v2.102.0, [`pkg/cmd/attestation/verification/extensions.go`](https://github.com/cli/cli/blob/v2.102.0/pkg/cmd/attestation/verification/extensions.go#L43-L51)
6. cli/cli v2.102.0, [`pkg/cmd/attestation/api/client.go`](https://github.com/cli/cli/blob/v2.102.0/pkg/cmd/attestation/api/client.go#L117)
7. GitHub Docs, [OpenID Connect reference](https://docs.github.com/en/actions/reference/security/oidc)
8. GitHub Docs, [Managing environments for deployment](https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/manage-environments)
9. GitHub Docs, [What is GitHub Pages?](https://docs.github.com/en/pages/getting-started-with-github-pages/what-is-github-pages)
10. GitHub Docs, [About custom domains and GitHub Pages](https://docs.github.com/en/pages/configuring-a-custom-domain-for-your-github-pages-site/about-custom-domains-and-github-pages)
11. GitHub Community, [Help with Repository Transfer #51286](https://github.com/orgs/community/discussions/51286)
