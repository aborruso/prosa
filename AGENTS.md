## Agent skills

### Issue tracker

Issues live in this repo's GitHub Issues (aborruso/prosa), through the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Domain docs

Single-context: one `GLOSSARY.md` and `docs/adr/` at the repo root, created when first needed. See `docs/agents/domain.md`.

### Documentation format

Files in `docs/`, `GLOSSARY.md` and `design/SPEC.md` follow OKF v0.2 (Open Knowledge Format): YAML frontmatter with at least `type`, then `title`, `description`, `tags`, `timestamp`; `docs/index.md` lists every file under `docs/`, `docs/log.md` gets a dated entry for each change. Run `node scripts/check-okf.mjs` before committing. See the rules in `CONTRIBUTING.md`.
