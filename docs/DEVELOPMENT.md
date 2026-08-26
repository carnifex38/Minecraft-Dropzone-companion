# Development and validation

This guide covers local setup and evidence expected from changes. Read `ARCHITECTURE.md` before changing gameplay or Java code.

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

## Commands

Use the checked-in wrapper from the repository root:

```powershell
# Windows PowerShell
.\gradlew.bat build
.\gradlew.bat runClient
.\gradlew.bat runServer
```

```bash
# macOS/Linux
./gradlew build
./gradlew runClient
./gradlew runServer
```

Other configured tasks:

- `gameTestServer` launches NeoForge's GameTest server, but the repository has no GameTests yet.
- `runData` runs data generation into `src/generated/resources`.
- `launch-test-client.bat` is a Windows convenience wrapper for `gradlew.bat runClient`.

The first build needs network access and may spend several minutes preparing Minecraft/NeoForge artifacts. A successful build writes `build/libs/dropzone-0.1.0.jar`. The development client uses the ignored `run/` directory.

## Baseline validation

For every change:

1. Run `gradlew build` with JDK 21.
2. Run `git diff --check`.
3. Inspect `git status --short` for generated or accidental files.
4. Review the complete diff for stale documentation, unintended side changes, and secrets or machine-specific paths.

`build` currently compiles and packages only. The test tasks report `NO-SOURCE`; never present a green build as proof of gameplay behavior.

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
- Test both target acquisition and continuation, including target loss/replacement.
- Cover a single melee hostile, a ranged hostile, an unreachable hostile, and a three-hostile swarm when relevant.
- Check same-owner pets for direct and sweep friendly fire.

### Navigation

- Test ordinary walking plus same-height and descending jump candidates.
- Test a successful landing, a missed landing, failed-edge blacklisting/replanning, and a non-jump alternative.
- Use `/dropzone debugpath` in the supported integrated-server setup.

### Inventory and equipment

- Test manual drag and shift-click in both directions.
- Confirm armor/equipment attributes update and the AI still sees hotbar indices `0..8`.
- Check main-hand/off-hand shield synchronization and menu invalidation by distance/ownership.

### Home and lifecycle

- Test valid home, missing home, invalid/replaced base storage, and cross-dimension behavior.
- Test ordinary owned-companion recovery, dismissal, release, reclaiming, and real death/drop paths as applicable.

### Rendering and skins

- Test classic and slim presets, hidden armor, rename, and missing/invalid local skin files.
- Verify a missing selected PNG falls back to Steve without crashing.

Use `/dropzone debugcombat` for target/combat logging. Both debug commands require permission level 2 and reset on restart. The Home Base radius overlay is client-local.

## Documentation and Git hygiene

- `README.md` owns newcomer setup, player-visible capabilities, and current gaps.
- `ARCHITECTURE.md` owns current runtime design and constraints.
- `DEVELOPMENT.md` owns build and validation detail.
- `AGENTS.md` is only the compact routing and always-on rule set.
- `CLAUDE.md` is a small Claude Code entry point.
- `src/main/templates/META-INF/neoforge.mods.toml` owns the in-game mod-list summary.

Keep those sources consistent. Do not commit the CurseForge instance, local worlds, local skin files, Gradle caches, or generated build artifacts.
