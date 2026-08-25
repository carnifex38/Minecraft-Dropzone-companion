# Dropzone Companion

Dropzone Companion is an early-stage [NeoForge](https://neoforged.net/) mod targeting Minecraft 1.21.1 and NeoForge 21.1.248. It adds a persistent, player-owned humanoid companion that can follow or roam, fight with configurable tactics, carry and equip items, and live at a player-defined home base.

The repository has moved well beyond the original M0-M4 outline that used to be here. The current code includes parkour-aware pathfinding, melee and ranged combat, survival behavior, a two-panel inventory, home dismissal and recovery, home defense, customization, lantern handling, and configurable follow/wander distances.

This is still a development project rather than a finished player release. See [Current state](#current-state) for the important gaps.

## What works today

- Claim an untamed companion and select Follow, Stay, or bounded Wander behavior.
- Choose Passive, Defensive, Reactive, or Aggressive combat stances.
- Choose Melee, Ranged, Adaptive, or Melee-First weapon tactics.
- Equip armor, main-hand/off-hand items, and a 36-slot companion inventory with a 9-slot AI hotbar.
- Jump one- and two-block gaps, take safe descending shortcuts, and recover from failed jump attempts.
- Retreat, heal from food or potions, kite groups, select reachable targets, swap weapons, and defend the owner.
- Set a home, record a future-duty base-storage position, and choose a home radius; dismiss the companion home; let it wander, sleep, and defend the base.
- Recover a still-owned companion from ordinary lethal damage at full health without losing gear. Released companions can be claimed or killed normally.
- Rename the companion, load local classic/slim skin presets, hide individual armor pieces visually, and optionally equip a lantern in dark areas.
- Inspect paths and combat decisions with in-game debug commands.

For the runtime design and file-level map, read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Current state

The project version is `0.1.0`. The original foundation/combat milestones M0-M4 are implemented, the later five-part combat hardening work is implemented, and the separate Home Base & Companion Management milestones M1-M5 are implemented.

The main incomplete areas are:

- Chat is a placeholder tab.
- Crop Farming and Animal Gathering can be toggled and persisted, but have no behavior yet.
- Base Storage can be assigned and persisted, but no duty deposits into or withdraws from it yet.
- There is no separate Guard mode; home defense is available through Home mode and the Defend Home duty.
- There is no spawn item, recipe, or survival acquisition loop. Development testing uses `/summon`.
- Home return and death recovery only teleport to a home in the companion's current dimension.
- Custom skin PNGs are client-local and are not transferred to other players.
- Path-debug packets are intentionally limited to the integrated-server/single-player setup currently used for testing.
- There are no unit, GameTest, or integration tests. GitHub Actions only runs `gradlew build`.
- Most screen labels and feedback messages are hard-coded English rather than language keys.

Milestone numbers are not globally unique in the history: the original foundation/combat roadmap and the later home-base roadmap each have their own M-series. Prefer feature names or qualified labels such as “Home Base M4.”

## Requirements

- A full JDK 21 installation. A JRE is not sufficient; `javac -version` should report 21.
- Network access on the first build so Gradle can download its distribution, NeoForge, mappings, and Minecraft development artifacts.
- Git for source control.

The Gradle wrapper currently uses Gradle 9.2.1, NeoForge 21.1.248, and Parchment mappings for Minecraft 1.21.1. NeoForge 21.1.248 is the compatibility baseline used by the deployment server and the maintainer's CurseForge test profile; coordinate any version change with the server. The generated mod metadata currently accepts NeoForge 21.1.248 or newer, which is not the same as proving compatibility against every newer 21.1.x build.

Before troubleshooting the project, check both Java selectors:

```text
java -version
javac -version
```

On Windows, also check `$env:JAVA_HOME`; Gradle honors it even when a newer Java appears first on `PATH`. `JAVA_HOME` must point to the JDK directory, not its `bin` directory and not a JRE.

## Build and run

From the repository root:

```powershell
# Windows PowerShell
.\gradlew.bat build
.\gradlew.bat runClient
```

```bash
# macOS/Linux
./gradlew build
./gradlew runClient
```

Windows users can also run `launch-test-client.bat`, which changes to the repository directory and invokes `gradlew.bat runClient`.

The first run can take several minutes while Minecraft and NeoForge artifacts are prepared. A successful build writes the mod JAR under `build/libs/`. `runClient` uses the ignored `run/` directory as its game directory.

### Java setup errors

- `Gradle requires JVM 17 or later`: `JAVA_HOME` is pointing at an old Java installation.
- `JavaCompiler ... is null`: Gradle is running on a JRE rather than a full JDK.

Point `JAVA_HOME` at a JDK 21 installation, open a new terminal (or update the current session), and retry.

## First in-game test

1. Run the development client and create a world with commands enabled.
2. Spawn a companion:

   ```mcfunction
   /summon dropzone:companion ~ ~ ~
   ```

3. With an empty hand, right-click the untamed companion to claim it.
4. With an empty hand, right-click it again to open the companion screen.
5. Use Behavior to set movement/combat choices, Inventory to move equipment and supplies, Home Base to set a home, and Customize to rename or select a local skin.

Home and storage assignment are two-step actions: click the button in the Home Base tab, then sneak-right-click the desired block. “Set Home” stores the adjacent standing space selected by the clicked face; “Assign Base Chest” accepts any block entity implementing Minecraft's `Container` interface.

## Local skins

Opening the Customize tab creates these folders inside the development game directory:

```text
run/dropzone/skins/classic/
run/dropzone/skins/slim/
```

Place PNG skins in the folder matching their player-model shape, then click Refresh. The selected skin ID is synced and persisted, but the PNG itself is not sent over the network. A client without the same file falls back to the default Steve texture.

## Debugging

These commands require command permission level 2 and reset when the server restarts:

```mcfunction
/dropzone debugpath
/dropzone debugcombat
```

`debugpath` renders the active path and jump execution state in the supported single-player development setup. `debugcombat` enables detailed server-log output for target and combat decisions. The Home Base tab also has a client-local Show Home Radius toggle.

## Repository map

```text
src/main/java/com/dorosz/dropzone/
├── Dropzone.java              common bootstrap and server-bound payload handlers
├── entity/                    companion state, registration, and domain enums
├── ai/                        movement, home-life, and lantern goals
│   ├── combat/                targeting, attacks, healing, retreat, and kiting
│   └── pathfinding/           custom path graph and jump execution
├── homebase/                  assignment and death-recovery event handlers
├── inventory/                 server-authoritative menu and equipment slots
├── network/                   custom payload record types
└── client/                    screens, rendering, skins, and debug overlays
```

Build configuration lives in `build.gradle` and `gradle.properties`; mod metadata is generated from `src/main/templates/META-INF/neoforge.mods.toml`. [AGENTS.md](AGENTS.md) is the compact agent entry point, [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) contains detailed build/validation guidance, and [CLAUDE.md](CLAUDE.md) is the Claude Code entry point.

## Contributing

Read [AGENTS.md](AGENTS.md) and [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) before changing behavior, and use [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) for validation. The AI goal priorities, client/server class-loading boundary, synced-data/NBT pairing, network ownership checks, and inventory slot ranges are all correctness-sensitive.

At minimum, run `gradlew build`. Behavior changes also need an appropriate `runClient` smoke test because the repository currently has no automated gameplay tests. Document exactly what was and was not exercised.

## License

The mod metadata currently declares **All Rights Reserved**. No separate license file is present.
