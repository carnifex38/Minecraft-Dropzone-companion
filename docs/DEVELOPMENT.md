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
- Test the break routine: a finished Mining job with cargo and a valid chest should walk over, deposit, then idle for the remainder of the break duration; with no chest assigned or empty cargo it should skip straight to idling; with Take Breaks disabled it should start the next job immediately. Verify the Work tab's break status/timer only appears while actually on break and counts down live, and that Break Duration and Job Timer changes take effect on the next break/job.
- Test the Work tab's job-priority list scrollbar at a small window height: it should appear only when the list's content (seven rows plus Enable All/Disable All, break status, Take Breaks, Break Duration, and Job Timer) exceeds the available height, and drag-reordering a job must still work correctly while scrolled.

### Mining: Scout

- Enable Mining with an exposed, allowed ore block within Search Radius and a pickaxe in the hotbar; verify the companion walks to it, equips the pickaxe (without disturbing an already-equipped better one), mines it, and the drop lands in cargo rather than the hotbar. Verify a full cargo hold pops the remainder at the mined block instead of losing it.
- Verify ore with `mobGriefing` disabled is never mined; re-enabling it resumes mining without any other change.
- Verify an ore block only exposed via a lava or water face is never targeted, but the same block is targeted once at least one non-fluid face is open.
- Verify the Mining whitelist/blacklist chip pickers actually gate Scout's target selection, not just persistence: a blacklisted ore is skipped even when reachable, and once a whitelist is set only its items are considered.
- Verify the Search Radius slider changes how far Scout will look from the companion's current position, and that raising Work Radius lets it range farther from home without changing Search Radius.
- Verify an unreachable target (walled off, or across a gap the companion cannot cross) is skipped up front rather than ever being selected; `/dropzone debugmining` should never show a box sitting on ground the companion cannot open a path into.
- Verify `/dropzone debugmining` toggles on/off, tracks the highlighted target as the companion selects a new one, turns red after a couple of seconds of failing to close the distance, and clears the moment the target is mined, abandoned, or the job stops.
- In a real generated world (not a GameTest structure), verify moving through an ore-sparse area with Mining enabled does not produce a visible stutter when the companion exhausts its Search Radius and finds nothing.

### Work Site markers

- Place a Work Site Marker and verify it faces away from the player, matching furnace/chest placement convention.
- Right-clicking a site you placed opens the Work Site screen; right-clicking one someone else placed shows the "Only the player who placed this Work Site can configure it" message instead and does not open anything.
- In the screen, changing Job to Mining reveals the nested Mining Task field; changing it away hides that field again. Verify both selections survive a world save/reload.
- Claim status shows "Unclaimed" with no companion holding the site, and the claiming companion's name once one does; Release Claim only appears while claimed and clears the claim immediately (verify from a second client that the change is visible there too, confirming the block-entity sync path).
- Breaking the marker drops itself as an item.
- With Job set to Mining and Mining Task set to Tunnel, the screen shows six sliders (Width, Height, Length, Forward/Side/Vertical Offset) and a Show Preview toggle; switching Mining Task away from Tunnel (or Job away from Mining) hides all of it, and switching back shows the same values you left it at.
- Toggle Show Preview on: a translucent box should appear in the world at the marker's position and facing, sized and positioned by the current slider values. Drag a slider and confirm the box updates live without closing the screen. Toggle it off and confirm the box disappears; reopening the screen later should remember whether it was left on.
- Confirm the preview box tracks Forward/Side/Vertical Offset in the expected directions relative to the marker's facing (forward extends away from/through the block per its placement direction; side and vertical can go either way).
- Confirm there is no excavation behavior yet - Tunnel's dig loop is a separate, not-yet-built step; this milestone only lets you configure and preview the shape.



### Rendering and skins

- Test classic and slim presets, hidden armor, rename, changed pixels under the same filename, deterministic sanitized-name collisions, deleted files, and malformed local skin files.
- Verify a missing selected PNG falls back to Steve without crashing.

Use `/dropzone debugcombat` for target/combat logging, and `/dropzone debugmining` to highlight Mining's current target block (green while approaching normally, red once it has taken longer than expected to reach) with a floating status label. All three debug commands require permission level 2 and reset on restart. Path and mining rendering are scoped to each invoking player; combat logging remains server-wide. The Home Base Home Radius and Work Radius overlays are both client-local.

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
