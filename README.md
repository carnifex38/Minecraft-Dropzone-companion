# Dropzone Companion

Dropzone Companion is an early-stage [NeoForge](https://neoforged.net/) mod targeting Minecraft 1.21.1 and NeoForge 21.1.248. It adds a persistent, player-owned humanoid companion that can follow or roam, fight with configurable tactics, carry and equip items, and live at a player-defined home base.

The repository has moved well beyond the original M0-M4 outline that used to be here. The current code includes parkour-aware pathfinding that also opens wooden doors and fence gates and climbs ladders/vines, melee and ranged combat, survival behavior, a two-panel inventory, home dismissal and recovery, home defense, customization, lantern handling, and configurable follow/wander distances.

This is still a development project rather than a finished player release. See [Current state](#current-state) for the important gaps.

## Current state

The implemented feature set is broad, but the repository is not release-ready:

- companions currently enter survival worlds only through commands; there is no natural spawn or acquisition item;
- Chat is a placeholder; the Work tab's job settings (Mining, Fishing, Farming, Husbandry, Wood Cutting, Cooking, Crafting, Courier) are real and persisted, but Mining, Wood Cutting, Farming, and now Fishing are the only jobs with runtime behavior so far - Mining's Scout scans near the companion for exposed, allowed, fluid-safe ore and mines it into cargo, and Tunnel/Branch/Quarry each dig a player-configured Work Site (Branch adds a multi-floor spiral staircase; Quarry is a full clear-cut with its own perimeter staircase); Wood Cutting's free-roam scan fells the whole trunk of an allowed nearby tree one log at a time, ignoring reach once felling has started, leaving leaves untouched, and its Grove Work Site clears every tree currently standing in a player-sized plot regardless of species, replanting a matching sapling from cargo at each trunk's base - a renewable farm that is never marked permanently done, unlike Mining's own Work Site tasks; Farming has no free-roam scan at all - only a Field Work Site, configured with a single crop (any vanilla or modded crop that extends Minecraft's own `CropBlock`, picked on the marker itself rather than the companion), which tills bare dirt/grass, plants, harvests mature crops, and replants immediately, indefinitely, ignoring the companion's own crop whitelist/blacklist; Fishing has both a Work Site (a Fishing Hole, requiring at least a 3x3 patch of open water near the marker) and, uniquely among every job so far, an opportunistic mode: with its Auto/Manual field set to Auto, a companion following or wandering the player who has a rod and finds qualifying water within its own Idle Radius will cast on its own initiative, entirely outside the Work tab's shared Home-only scheduler, and deposit each catch into its assigned chest immediately (falling back to cargo if none is set) rather than waiting for a between-job break; the Work Site path deposits every catch into cargo with no filtering instead and never marks the hole permanently done, same as before. Either way the companion casts and reels a genuine fishing rod using the real vanilla hook/bobber mechanic rather than an instant catch. Husbandry also has a Work Site (a placed pen marker storing its own width/length footprint, editable on the marker itself) and five independently-toggleable tasks: Collect Milk and Shear Wool use a genuine vanilla bucket/shears interaction (no cooldown on milking; a sheep already sheared is skipped until it eats grass on its own), Collect Eggs picks up whatever a chicken already dropped nearby or, if nothing has dropped yet, nudges that chicken's own lay timer rather than waiting out the full five-to-ten real-world minutes, Breed Animals feeds each species its real vanilla food item (wheat for cows/sheep, carrots for pigs/rabbits, wheat seeds for chickens) to any two eligible adults of the same kind and lets vanilla's own breeding goal handle the rest, and Auto-Slaughter Surplus keeps every one of cows/sheep/chickens/pigs/rabbits at or under a configured population cap per species, culling only adults with no custom name and no leash - vanilla farm animals have no true ownership concept to check instead. A companion holding multiple configured pens works through them via a real first-come-first-served queue - each pen flags itself the moment it actually has real work waiting, and the companion drains one pen's queue fully before moving to whichever other pen has been waiting longest, rather than requiring the player to keep manually reassigning it. Crafting has its first slice: a Workshop Work Site (a marker with a crafting table within three blocks of it) carrying a RimWorld-style bill list on the marker's own screen - each bill names any item with an ordinary crafting-table recipe, either "do X times" (clears itself when done) or "until you have X" (keeps the chest stocked forever); the companion pulls the materials from its own assigned chest, crafts at the table with real recipe assembly (container items like buckets come back), delivers the results to that chest, and sets aside any bill it has no materials for so its other jobs keep running until the materials turn up; companions also now stand beside chests and work stations instead of on top of them for every chest trip. A marker can also be a Storehouse: its chests and barrels are shared storage, every job fetches seeds, saplings, rods, feed, building blocks, and crafting materials from there when its own chest lacks them, and deposits and crafted output land there while it is set to receive them (own chest as fallback). A chest placed within 4 blocks of a job's marker is that site's own supply and is read before the companion's chest and the storehouse, and a companion missing its pickaxe, axe, or hoe fetches one from any of those before starting the job. A Courier job keeps those site chests stocked: every job-site marker can carry Stock rules ("keep 16 wheat seeds here") and a Courier fetches the shortfall from the storehouse and delivers it, one claimed rule at a time; with nothing to deliver it empties companions' own chests into the storehouse, leaving each companion's job supplies and anything on the storehouse's "Never Collect" list (seeds, saplings, and bone meal by default, editable with a search over every item) behind. Only Cooking still does nothing; the between-job break (deposits cargo at the assigned base chest if one is set, then idles for a configurable duration) runs regardless of which job finished, and a Job Timer setting caps how long any single job runs before yielding to a break or the next eligible job;
- dismissal and death recovery only use homes in the companion's current dimension;
- custom PNG skins are local to each client and most UI text is hard-coded English;
- automated JUnit and NeoForge GameTests cover core state contracts, but rendering, full multiplayer behavior, and broad gameplay still require the manual matrices in the development guide.

See [Architecture](docs/ARCHITECTURE.md) for the system map, [Implementation contracts](docs/IMPLEMENTATION.md) for exact behavior and known failure modes, and [Development](docs/DEVELOPMENT.md) for validation expectations.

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
.\scripts\run-gametests.bat
.\gradlew.bat runClient
```

```bash
# macOS/Linux
./gradlew build
./scripts/run-gametests.sh
./gradlew runClient
```

Windows users can also run `launch-test-client.bat`, which changes to the repository directory and invokes `gradlew.bat runClient`.

The Gradle run tasks provision the pinned Minecraft and NeoForge development runtime, so repository testing does not require a separate launcher profile or NeoForge installation. The first run can take several minutes while those artifacts are prepared. A successful build writes the mod JAR under `build/libs/`. `runClient` uses the ignored `run/` directory as its game directory.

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

For an existing single-player world without commands, use **Open to LAN**, enable cheats, and start the LAN world before summoning. `/summon minecraft:pig ~ ~ ~` is a useful permission sanity check: if it fails too, the problem is command access rather than Dropzone's entity registration.

Home and storage assignment are two-step actions: click the button in the Home Base tab, then sneak-right-click the desired block. “Set Home” stores the adjacent standing space selected by the clicked face; “Assign Base Chest” accepts any block entity implementing Minecraft's `Container` interface.

## Local skins

Client renderer setup creates these folders inside the development game directory:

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

`debugpath` renders the active path and jump execution state only for the permission-level-2 player who enabled it. `debugcombat` enables detailed server-log output for target and combat decisions. The Home Base tab also has a client-local Show Home Radius toggle.

## License

The mod metadata currently declares **All Rights Reserved**. No separate license file is present.
