# Agent entry point

Keep this file small: it is standing context for repository agents. Load the detailed guide that matches the task instead of treating this file as the architecture manual.

Dropzone Companion is a Java 21 NeoForge mod targeting Minecraft 1.21.1 and NeoForge 21.1.248. It implements a persistent humanoid `TamableAnimal` with configurable movement, combat, inventory, home-base behavior, and appearance.

## Read on demand

| Need | Read |
| --- | --- |
| Product status, setup, or first in-game test | `README.md` |
| Runtime architecture, state, AI priorities, networking, or package ownership | `docs/ARCHITECTURE.md` |
| Detailed gameplay contracts, tuning rationale, external API assumptions, or known defects | `docs/IMPLEMENTATION.md` |
| The Chat/Relationship/Behavior system's full design (personality, relationship, gifting, barks, chat, banter, speech bubble, config) | `docs/chat-relationship-behavior-spec-v2.md` (the source of truth for that effort; `docs/IMPLEMENTATION.md`'s own entries summarize per-milestone decisions rather than restating it) |
| JDK/Gradle setup, validation, manual test matrices, or Git hygiene | `docs/DEVELOPMENT.md` |
| Performance audit findings (open tick-budget hot spots, where they are, how to measure them, and their status) | `docs/PERFORMANCE_AUDIT.md` |
| Pinned versions and CI behavior | `gradle.properties`, `build.gradle`, `.github/workflows/build.yml` |
| Why existing code behaves a certain way | Owning source, recent `git log`, then `git blame` |

Before changing gameplay or Java code, read `docs/ARCHITECTURE.md`, the relevant section of `docs/IMPLEMENTATION.md`, and the owning source completely enough to understand its invariants. Before running or claiming validation, read `docs/DEVELOPMENT.md`.

## Always-on rules

- Code and tests outrank prose. When they disagree, verify the behavior and update stale documentation in the same change.
- Maintainers can decide desired player behavior; derive implementation details from the repository and authoritative Minecraft/NeoForge APIs rather than asking them to reconstruct the code.
- Inspect `git status` first and preserve unrelated user changes. Do not commit generated output, `.gradle/`, `build/`, `run/`, IDE files, or local skins.
- Keep the server authoritative. Owner-only payloads must resolve the companion from the sending player's level, verify ownership, and validate values again server-side.
- Protect client/server class-loading boundaries. Client classes belong behind `Dist.CLIENT` registration or an equivalent safe boundary.
- Treat synced-data/NBT pairing, backward-compatible defaults, AI goal priorities/flags, and inventory slot/index ranges as load-bearing. Read their architecture sections before editing them.
- Make the smallest coherent change and reuse existing vanilla/NeoForge primitives and project patterns.
- Use feature names or qualified milestone names such as “Home Base M4.” Bare M-numbers are ambiguous because the history contains multiple milestone series.
- Do not write comments or Javadocs in hand-maintained source or configuration. Generated Gradle wrapper scripts and documentation are exempt. Use self-describing names and types, then update `docs/IMPLEMENTATION.md`, `docs/ARCHITECTURE.md`, or `docs/DEVELOPMENT.md` when non-obvious behavior, rationale, or validation requirements change.
- New player-facing text is a translation key (`Component.translatable`) with an entry in `assets/dropzone/lang/en_us.json`, never a hardcoded `Component.literal` string. Reuse an existing key (mod-defined or vanilla, e.g. `gui.cancel`) over adding a duplicate. Debug/operator-only output (`/dropzone debug*` command feedback, `Dropzone.LOGGER.*`) and content that already carries its own localization (an item's `getHoverName()`, a player-typed name) are the exceptions - see `docs/IMPLEMENTATION.md`'s Localization M10 entries for the reasoning and edge cases already worked through.
- Player-facing text (the lang file, personality bios, `README.md`, `docs/index.html`) never gives a companion a gender: say "the companion" first, then singular "they/their", or reword without a pronoun. `PlayerFacingGenderTest` enforces it for the lang file and the personality bios; developer docs and log messages are exempt.
- Player-facing text that names a key or mouse button takes it as a `%s` argument built with `Component.keybind(<binding name>)`, never a typed letter, so it follows the player's rebinding. Mod binding names live in `client/ModKeyNames`; `ControlsGuideTest` pins the Controls & Menus guide to that rule.
- Update `README.md`, architecture, implementation contracts, development guidance, and mod metadata whenever a change makes their current-state claims inaccurate.
- At minimum, run `gradlew build`, `git diff --check`, and inspect final status. Run the platform GameTest wrapper for gameplay, persistence, networking, menu, or lifecycle changes. Never describe either automated layer as coverage beyond its assertions.

## GitHub work tracking

Every deliberate incomplete feature or newly discovered implementation gap should have one discoverable GitHub issue. Search open and closed issues first, include evidence and acceptance criteria, and link related work rather than creating duplicates.

Use milestones for repository-scoped delivery targets such as a release or named initiative. Use a GitHub Project only when the team needs a board/roadmap, custom fields, automation, or cross-milestone/cross-repository views.
