# Dropzone Companion

A NeoForge (Minecraft 1.21.1) mod adding an NPC companion that follows the player, fights
alongside them, guards a base, and — eventually — performs slice-of-life chores (sleep,
cleaning, wandering).

Current focus: a custom parkour-capable pathfinding system and a smart combat AI.
See the implementation plan for architecture and milestone details.

## Building / running

```
./gradlew build       # compile + test
./gradlew runClient    # launch a dev client
```

First build downloads a JDK 21 toolchain (via Gradle's Foojay resolver) plus decompiled
Minecraft/NeoForge artifacts — expect it to take a while and need network access.

## Status

- **M0** — scaffold, `dropzone:companion` entity registered (`TamableAnimal`), placeholder
  humanoid renderer, vanilla wander AI only. *(current)*
- **M1** — custom `PathNavigation`/`NodeEvaluator` plumbing (no new movement types yet).
- **M2** — parkour gap-jump pathing.
- **M3** — melee combat AI (owner-target-sharing, defend-owner).
- **M4** — combat polish (strafing, ranged, guard-position).
- Later — chores/sleep/cleaning via a `Brain` added alongside the combat/follow Goals.
