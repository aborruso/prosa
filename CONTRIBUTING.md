# Contributing to Prosa

Thank you for helping. Reports and ideas are as welcome as code.

## How a change gets in

1. **Open an issue**, in English: what happens, why it matters, and what you propose. If a page shows the problem, link it, as long as it is public.
2. **Branch** from `main`, named after the change (`fix/...`, `feature/...`, `docs/...`).
3. **Check it on a phone** with a release build, if the change touches the app. See [docs/build-and-install.md](docs/build-and-install.md) and [docs/phone-testing.md](docs/phone-testing.md).
4. **Open a pull request** that closes the issue (`Fixes #n`) and says what you checked and how.

The rest of the workflow, releases included, is in [docs/workflow.md](docs/workflow.md).

## Rules

- No code that gets around paywalls or logins.
- Never commit signing keys, passwords or other secrets.
- Documentation follows [OKF](https://github.com/GoogleCloudPlatform/knowledge-catalog/blob/main/okf/SPEC.md) v0.2 (Open Knowledge Format): in `docs/`, `GLOSSARY.md` and `design/SPEC.md`, every file starts with a YAML frontmatter that has at least `type` (and preferably `title`, `description`, `tags`, `timestamp`); `index.md` lists the files, `log.md` records changes under `## YYYY-MM-DD` headings. Check with `node scripts/check-okf.mjs`; CI runs it on every pull request.

## Use of AI

Prosa is developed with the help of an AI assistant (Claude, by Anthropic). A person decides what to build, reviews every change and tests it on a phone before it is merged. Commits written with the assistant say so with a `Co-Authored-By` line.

Contributions made with AI tools are welcome, on these conditions:

- **Say so** in the pull request: which tool, and for what part of the change.
- **Review and test** it yourself: you must understand the code you propose and be able to explain it.
- **You are responsible** for the contribution, as for any other: it must be yours to give under the project's [MIT licence](LICENSE), and it must not copy code under other terms.
