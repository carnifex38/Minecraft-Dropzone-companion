# Development and validation

This guide covers local setup and evidence expected from changes. Read `ARCHITECTURE.md` before changing gameplay or Java code, then use `IMPLEMENTATION.md` for the affected subsystem's detailed contracts and known failure modes.

## Compatibility baseline

- Minecraft 1.21.1
- NeoForge 21.1.248
- Java 21
- Gradle wrapper 9.2.1
- ModDevGradle 2.0.144
- Parchment 2024.11.17 for Minecraft 1.21.1

NeoForge 21.1.248 matches the deployment server and the maintainer's CurseForge test profile. Coordinate upgrades with the server owner. The generated mod dependency range accepts NeoForge 21.1.248 or newer, but later builds remain unverified until tested.

## Java setup

Use a full JDK 21. A JRE can start Gradle but NeoForm artifact creation needs `javax.tools.JavaCompiler`.

Check all relevant selectors before debugging the project:

```text
java -version
javac -version
```

On Windows, also inspect `$env:JAVA_HOME`. Gradle honors it even when a newer Java appears first on `PATH`. Point it at the JDK directory, not `bin` and not a JRE.

Common failures:

- `Gradle requires JVM 17 or later`: `JAVA_HOME` points to an old Java installation.
- `JavaCompiler ... is null`: the selected Java 21 installation is a JRE, not a JDK.

CurseForge's Minecraft installation may include a full Java 21 runtime under its `java-runtime-delta` directory. It is suitable for a one-session `JAVA_HOME` when `javac -version` confirms 21; do not hard-code a contributor-specific absolute path into build files.

Homebrew installs OpenJDK 21 as a keg-only formula on Apple Silicon. A one-command build can select it without changing global Java configuration:

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew build
```

The optional `/Library/Java/JavaVirtualMachines` symlink and a permanent `PATH` change are not required when `JAVA_HOME` is supplied explicitly.

## Commands

Use the checked-in wrapper from the repository root:

```powershell
# Windows PowerShell
.\gradlew.bat build
.\gradlew.bat test
.\scripts\run-gametests.bat
.\gradlew.bat runClient
.\gradlew.bat runServer
```

```bash
# macOS/Linux
./gradlew build
./gradlew test
./scripts/run-gametests.sh
./gradlew runClient
./gradlew runServer
```

Other configured tasks:

- `runGameTestServer` launches NeoForge's GameTest server directly. Prefer the platform wrapper above because it also rejects a run that discovers zero tests.
- `runData` runs data generation into `src/generated/resources`.
- `launch-test-client.bat` is a Windows convenience wrapper for `gradlew.bat runClient`.

The first build needs network access and may spend several minutes preparing Minecraft/NeoForge artifacts. A successful build writes `build/libs/dropzone-0.1.0.jar`. The development client uses the ignored `run/` directory.

### Build structure

- The wrapper uses the Gradle 9.2.1 binary distribution. Switching to the `all` distribution is only useful when IDE-attached Gradle sources and documentation justify the larger download; regenerate the wrapper consistently if that changes.
- `src/generated/resources` participates in the main resource set. Blockbench `.bbmodel` files and data-generator cache files are excluded from packaged output.
- Mod metadata is expanded from `src/main/templates/META-INF/neoforge.mods.toml` by `generateModMetadata`; IDE synchronization runs that task automatically.
- Configured development launches are client, server, GameTest server, and data generation. Client/server logging enables the `REGISTRIES` marker at debug level.
- JUnit 5 covers pure Java state machines. NeoForge GameTests live in `DropzoneGameTests`; the text fixture at `src/gametest/empty.nbt.base64` is decoded into the generated main resource set so binary NBT remains reproducible and reviewable.
- `localRuntime` extends the runtime classpath for development-only optional mods without publishing them as transitive dependencies. It is currently empty.
- Java compilation uses UTF-8. IDEA import requests sources and Javadocs for dependencies.
- The publishing block creates a Maven publication targeting the repository-local `repo/` directory; no remote publication target is configured.
- Generated metadata declares required NeoForge and Minecraft dependencies on both logical sides. There are no mixins, access transformers, coremods, update URL, issue URL, homepage, logo, author, or OpenGL feature declaration.

## Baseline validation

For every change:

1. Run `gradlew build` with JDK 21.
2. Run `scripts/run-gametests.sh` or `scripts\run-gametests.bat` for gameplay, persistence, networking, menu, or lifecycle changes.
3. Run `git diff --check`.
4. Inspect `git status --short` for generated or accidental files.
5. Review the complete diff for stale documentation, unintended side changes, and secrets or machine-specific paths.

`build` compiles, packages, and runs discovered JUnit tests. It does not start Minecraft. The GameTest wrappers start a headless NeoForge server, propagate test failures, and fail when the completion count is zero. CI runs both layers. Neither layer replaces focused client, dedicated-server, rendering, or multiplayer validation outside its assertions.

**`@GameTest(template = "empty")`'s surrounding world is not guaranteed air, and which real terrain a given test lands on is not stable across edits.** The template itself is a literal 1×1×1 air block, but each test's structure is placed at a position GameTest assigns based on registration order — so inserting or removing a test anywhere in `DropzoneGameTests.java` can shift every *later* test onto a different absolute region of real, generated terrain than it previously occupied. A test that never explicitly clears the space it needs (a line-of-sight lane, a path a mob needs to walk, headroom above a mined row) can pass by pure luck of whatever terrain happened to be at its old slot, then fail the moment an unrelated test is added earlier in the file — not because the change touched anything the failing test cares about, but because its slot moved onto different ambient terrain. When a previously-green test fails after adding tests elsewhere with no other explanation, check this first before assuming a real regression. The fix is always the same: explicitly clear/floor every cell the test's own logic depends on (approach lanes, headroom, a real walkable corridor for anything that calls real pathfinding) rather than leaving it to whatever the template's surroundings happen to contain.

**The GameTest server's world clock is shared across the whole run, not reset per test, and the underlying world save persists across separate `runGameTestServer` invocations too.** `ServerLevel.getDayTime()` is one value for the entire shared level; a test that calls `level.setDayTime(...)` to simulate night — or simply the world's own accumulated real time across many prior runs — leaks into every test that runs afterward and checks day/night state, changing their behavior with no relation to what they're actually testing. Any behavior gated on time-of-day (`CompanionTimeOfDay.isNight`) is especially exposed if it runs early in a job behavior's `tick()`/`isDomainReady()`, since a polluted clock can silently redirect an unrelated test's entire code path. `DropzoneGameTests.createCompanion` (called first by nearly every test) forces a known daytime value before each test as the general fix; a test that specifically wants night behavior sets its own value afterward and must not assume that value survives past its own test.

## Focused manual validation

Use `runClient` for behavior work and report exactly what was exercised.

### State and persistence

- Summon, claim, modify the affected setting, save, and reload.
- Load an older entity with the new key absent and verify its compatibility default.
- Verify invalid enum/string/numeric data degrades safely when relevant.

### Networking and side boundaries

- Verify a non-owner cannot apply the request.
- Verify values are clamped/capped server-side, not only in the screen.
- Run a dedicated server when common/client loading or payload registration changes; an integrated client is not proof of dedicated-server safety.

### AI and combat

- Exercise every affected mode, stance, and profile transition.
- Test both target acquisition and continuation, including target loss/replacement; switching to Passive during an active fight must clear the target and stop attacks/navigation.
- Cover a single melee hostile, a ranged hostile, an unreachable hostile, and a three-hostile swarm when relevant.
- Check same-owner pets for direct and sweep friendly fire with the owner online and offline; UUID-based ally protection must hold in both cases.

### Navigation

- Test ordinary walking plus same-height and descending jump candidates.
- Test a successful landing, a missed landing, failed-edge blacklisting/replanning, and a non-jump alternative.
- Include a two-way gap whose endpoints can jump back to one another and verify each coordinate has one A* node state without reverse-edge cycling.
- Use `/dropzone debugpath` in integrated and dedicated-server setups. Verify only the invoking permission-level-2 player receives rendering, disabling clears immediately, permission loss stops updates, non-op players remain isolated, and entity unload/dimension change/logout clears stale paths. Existing custom names and visibility must remain unchanged.

### Inventory and equipment

- Test manual drag and shift-click in both directions.
- Confirm armor/equipment attributes update and the AI still sees hotbar indices `0..8`.
- Check main-hand/off-hand shield synchronization and menu invalidation by distance/ownership.
- Keep the menu open while food and potion consumption starts, completes, and is canceled; move or replace the source hotbar stack and verify the pending use cancels without loss, overwrite, duplication, or a free effect.
- Fill storage before consuming a container-returning item and verify the result is inserted or dropped rather than discarded.

### Home and lifecycle

- Test valid home, missing home, invalid/replaced base storage, and cross-dimension behavior.
- Test invalid Base Storage and unsafe Home clicks; assignment must remain armed with feedback. Verify successful completion, replacement, exact timeout feedback, logout, player dimension change, companion unload/removal, release, real death, and ownership loss all clean up the transient assignment.
- Test home recovery with a solid head block, no supporting floor, fluids, partial collision shapes, unloaded chunks, world-border overlap, and a completely blocked 16-block upward column; no failed validation may teleport to the unsafe fallback.
- Test bed discovery at minimum and maximum radius, with no bed, multiple distances, an occupied bed, both bed halves, a compatible modded Home POI, and a modded bed without required vanilla properties. The nearest compatible free bed must win and incompatible beds must not throw.
- Test ordinary owned-companion recovery, dismissal, release, reclaiming, and real death/drop paths as applicable.

### Rendering and skins

- Test classic and slim presets, hidden armor, rename, changed pixels under the same filename, deterministic sanitized-name collisions, deleted files, and malformed local skin files.
- Verify a missing selected PNG falls back to Steve without crashing.

Use `/dropzone debugcombat` for target/combat logging. Both debug commands require permission level 2 and reset on restart. Path rendering is scoped to each invoking player; combat logging remains server-wide. The Home Base radius overlay is client-local.

## Documentation and Git hygiene

- `README.md` owns newcomer setup, player-visible capabilities, and current gaps.
- `ARCHITECTURE.md` owns current runtime design and constraints.
- `IMPLEMENTATION.md` owns detailed contracts, tuning rationale, external API assumptions, and known defects.
- `DEVELOPMENT.md` owns build and validation detail.
- `AGENTS.md` is only the compact routing and always-on rule set.
- `CLAUDE.md` is a small Claude Code entry point.
- `src/main/templates/META-INF/neoforge.mods.toml` owns the in-game mod-list summary.

Keep those sources consistent. Do not commit the CurseForge instance, local worlds, local skin files, Gradle caches, or generated build artifacts.

Hand-maintained source and configuration are intentionally comment-free. This covers Java, Groovy build logic, properties, metadata templates, ignore rules, attributes, and launcher scripts; generated Gradle wrapper scripts and Markdown documentation are exempt. Prefer self-describing names and types for local behavior. Move non-obvious cross-class rationale into `IMPLEMENTATION.md` and validation obligations into this guide. Do not reintroduce milestone diaries, issue transcripts, or comments that paraphrase the next statement. If an external constraint truly requires a source-level pointer, keep it to a short reference to a stable documentation heading.
