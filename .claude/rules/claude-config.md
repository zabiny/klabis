---
paths:
  - ".claude/skills/**"
  - ".claude/agents/**"
  - ".claude/rules/**"
  - "**/CLAUDE.md"
---

# Skills, agents, rules and CLAUDE.md

- Use the `skill-expert` skill when authoring or reviewing a skill; `mattpocock-skills:writing-for-agents` for the writing itself.
- One owner per rule: a convention lives in one place (skill, rule or CLAUDE.md) and the others link to it.
  - **Skill** — large reference or a procedure loaded on demand (`backend-patterns`, `klabis-api-spec`, `hal-navigator-patterns`, `gherkin-bdd`, workflows).
  - **Rule** (`.claude/rules/`, scoped by `paths`) — short conventions for one area of files, and the pointer to the skill that area needs.
  - **CLAUDE.md** — what applies to the whole project or component regardless of the file (build/run, profiles, architecture).
  - **Hookify / hooks** — what must be enforced, not just advised.
- After editing `backend-patterns`, run its `scripts/check-refs.sh`.
