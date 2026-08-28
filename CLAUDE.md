# Claude Code entry point

Read `AGENTS.md` first. It routes tasks to the smallest relevant source of context:

- `README.md` for product status and onboarding.
- `docs/ARCHITECTURE.md` before changing gameplay or Java code.
- `docs/IMPLEMENTATION.md` for detailed subsystem contracts and known defects.
- `docs/DEVELOPMENT.md` before building, testing, or claiming validation.

Do not write comments or Javadocs in hand-maintained code or configuration. Use self-describing names and types, then update `docs/IMPLEMENTATION.md`, `docs/ARCHITECTURE.md`, or `docs/DEVELOPMENT.md` when non-obvious behavior, rationale, or validation requirements change.

Keep this file small; `AGENTS.md` is canonical when guidance conflicts.
