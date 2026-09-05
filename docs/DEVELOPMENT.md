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
- JUnit 5 covers pure Java state machines - this is enforced by the build, not just convention: the test source set has no Minecraft/NeoForge classes on its compile classpath at all (confirmed directly: referencing `net.minecraft.core.BlockPos` from a JUnit test fails with "package net.minecraft.core does not exist"), so anything needing even a simple Minecraft value type belongs in a GameTest instead. NeoForge GameTests live in `DropzoneGameTests`; the text fixture at `src/gametest/empty.nbt.base64` is decoded into the generated main resource set so binary NBT remains reproducible and reviewable.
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

**Every GameTest owns a 32x24x32 box.** `src/gametest/empty.nbt.base64` decodes to an empty structure of that size (regenerated by a small script in the session that introduced it; its NBT is just `size`, an air palette, no blocks, data version 3955), so the framework spaces tests 37 blocks apart on x and 38 on z, clears each box to air, and lays stone beneath it. A test's blocks, markers, pools, and pens therefore land inside its own box as long as it stays within relative 0..31 on x and z and 0..23 on y, which every test does apart from a few that reach a handful of blocks negative (still well inside the 5-block gap) and one deliberate far-away teleport. Until 2026-09-04 the template was a single air block, every test built into the shared world with only the grid gap between neighbors, and a rotating pool of a dozen or so tests failed on any given run from neighbors overwriting blocks, wide scans picking up neighbors' ores and animals, and companions claiming neighbors' sites - a whole memory file's worth of calibration that is now moot. Two failures survived the change and turned out to be real defects the pool had hidden for weeks: `husbandryNeverMilksBabyCow` (a companion with cargo and no chest anywhere started a drop-off trip to nowhere and reported work forever - `shouldVisitChestForCargo` now requires a deposit target) and `anglerRigCastsFromASafeApproachDistanceReliablyLandInWater` (it asserted casts from 6 blocks, a distance the controller never stands at; a vanilla hook aimed straight at the water lands short from there, so the test now covers the 3 to 4 blocks the shore finder actually produces). Lesson: a failure that reproduces identically on every run is a bug even when a flaky pool exists around it - and the pool itself was worth killing at the root rather than documenting further. If a test needs more room than the box, enlarge the template rather than leaning on the gap: the generator is trivial, and the suite still finishes in under ten seconds.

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
- Place a closed wooden door between the companion and a Follow/Wander/Home-wander target and confirm it opens the door on approach, walks through, and closes it again shortly after passing - not standing there stuck against it. Confirm an iron door is never opened (the companion should route around one, not stall at it).
- Place a closed fence gate between the companion and a target (a fenced pen is the realistic case - Husbandry markers are typically fenced) and confirm the same open-walk through-close behavior as the wooden door test above, including on a companion that has to route straight through the gate with no way around. This is the one door/ladder capability GameTests fully cover end-to-end (routing and goal timing both), unlike jump execution or ladder climbing below, so a manual failure here likely means something changed underneath the passing tests, not an untested code path.
- Place a companion right up against a plain fence (no gate) with the far side otherwise reachable and confirm it never attempts to jump over it - no hop-and-bounce-off-the-collision animation, no repeated jump attempts stuck at the fence line. It should route around if a path exists, or simply stop trying if the fence fully encloses it (a real, previously-shipped, live-play-caught bug: the gap-jump acceptance check missed a fence's own collision spilling into the block above it, making a bare fence look like a clear 2-3 block hop). Confirm the same holds with a corner or short run of fence, not just a long wall - the gap-jump directions reach diagonally too.
- Place a ladder against a wall with a target above and confirm a Follow/Wander/Home-wander companion actually climbs it rather than stalling at the base or wandering off to find another route - this is manual-only, like jump execution: GameTests never spawn or tick a companion, so only the graph side (a computed `Path` threading the ladder column) is covered automatically. Repeat descending a ladder from a position already inside the column. Try a vine-covered wall too, not just a placed ladder, and confirm the companion never tries to climb scaffolding (out of scope). Confirm a companion approaching a descending shaft from level ground beside its exposed top rung does not attempt to enter it there - this is a known, documented scope limit, not a regression.
- Build a ladder with nothing but open air directly above its last rung - no sideways solid step, no continuation - and confirm the companion never tries to path there at all (a real, previously-shipped, live-play-caught regression let it climb into that open air and immediately fall back down, having nothing to stand on). It should route to solid ground beside the column instead, exactly like every other ladder test above.

### Inventory and equipment

- Test manual drag and shift-click in both directions.
- Confirm armor/equipment attributes update and the AI still sees hotbar indices `0..8`.
- Check main-hand/off-hand shield synchronization and menu invalidation by distance/ownership.
- Keep the menu open while food and potion consumption starts, completes, and is canceled; move or replace the source hotbar stack and verify the pending use cancels without loss, overwrite, duplication, or a free effect.
- Fill storage before consuming a container-returning item and verify the result is inserted or dropped rather than discarded.

### Ground item pickup

- Drop an item near a companion (any item, not just a job-related one) and verify it walks over and auto-collects it into cargo within a second or two, the same way a player picking it up would - no job needs to be enabled and no goal targets the item directly, so this only fires once ordinary movement happens to bring the companion within reach.
- Fill cargo completely, then drop a stack near the companion and confirm the entity is not deleted - it should sit on the ground unchanged (or reduced only by however many items fit into any remaining partial stack) rather than vanishing into a full inventory.
- Confirm a picked-up item never lands in an equipment slot or the hotbar (drop a weapon/armor piece the companion has nothing equipped in that slot for, and confirm it goes to cargo, not auto-equipped).

### Home and lifecycle

- Test valid home, missing home, invalid/replaced base storage, and cross-dimension behavior.
- Test invalid Base Storage and unsafe Home clicks; assignment must remain armed with feedback. Verify successful completion, replacement, exact timeout feedback, logout, player dimension change, companion unload/removal, release, real death, and ownership loss all clean up the transient assignment.
- Test home recovery with a solid head block, no supporting floor, fluids, partial collision shapes, unloaded chunks, world-border overlap, and a completely blocked 16-block upward column; no failed validation may teleport to the unsafe fallback.
- Test bed discovery at minimum and maximum radius, with no bed, multiple distances, an occupied bed, both bed halves, a compatible modded Home POI, and a modded bed without required vanilla properties. The nearest compatible free bed must win and incompatible beds must not throw.
- Test ordinary owned-companion recovery, dismissal, release, reclaiming, and real death/drop paths as applicable.
- Test the break routine: a Mining job whose Job Timer stretch runs out, with cargo and a valid chest, should walk over at its next completed block, deposit, then idle for the remainder of the break duration; with no chest assigned or empty cargo it should skip straight to idling; with Take Breaks disabled it should rotate to another enabled job with work (or continue the same one) immediately. A job that simply runs out of work must not start a break at all - the next job with work should start within two seconds. Verify the Work tab's break status/timer only appears while actually on break and counts down live, and that Break Duration and Job Timer changes take effect on the next break/job.
- Test the Work tab's job-priority list scrollbar at a small window height: it should appear only when the list's content (seven rows plus Enable All/Disable All, break status, Take Breaks, Break Duration, and Job Timer) exceeds the available height, and the tier badges and enable dots must still hit-test correctly while scrolled.
- Click a job row's tier badge: left click should step 3 -> 2 -> 1 -> 4 and right click the reverse, the badge color should change with the tier (solid accent for 1, faded accent for 2, neutral 3, dimmed 4), hovering it should show the tooltip explaining the rules, and the value must survive closing and reopening the screen and a world reload. Clicking the badge must not open that job's card or toggle its enable dot. With two jobs both having work, put one at tier 1 and the other at tier 3 and confirm the tier 1 job takes over at the running job's next completed unit of work rather than waiting for the Job Timer; put both at the same tier and confirm they alternate only when a stretch ends.
- With two companions that both have the same job enabled and one Work Site between them, wait for the working companion to yield (end of its Job Timer stretch, or a higher-tier job appearing) and confirm the other companion claims the site within a few seconds instead of waiting out the five-minute claim timeout. Confirm a combat interruption does *not* hand the site over.
- With a different job's card currently open, change another row's tier several times in a row. Confirm the row never moves (the list order is fixed), the badge highlights under the cursor, and the open card stays on the job it already showed rather than switching to the row whose badge was clicked.
- Send a companion to dig a Tunnel far enough from Home that it ends up well outside the configured Home Radius by the time the dig finishes. Once the site releases, confirm the companion wanders near the actual Home position (within Home Radius), not near wherever it happened to be standing when the job completed.

### Mining: Scout

- Enable Mining with an exposed, allowed ore block within Search Radius and a pickaxe in the hotbar; verify the companion walks to it, equips the pickaxe (without disturbing an already-equipped better one), mines it, and the drop lands in cargo rather than the hotbar. Verify a full cargo hold pops the remainder at the mined block instead of losing it.
- Verify ore with `mobGriefing` disabled is never mined; re-enabling it resumes mining without any other change.
- Verify an ore block only exposed via a lava or water face is never targeted, but the same block is targeted once at least one non-fluid face is open.
- Verify the Mining whitelist/blacklist chip pickers actually gate Scout's target selection, not just persistence: a blacklisted ore is skipped even when reachable, and once a whitelist is set only its items are considered.
- Verify the Search Radius slider changes how far Scout will look from the companion's current position, and that raising Work Radius lets it range farther from home without changing Search Radius.
- Verify an unreachable target (walled off, or across a gap the companion cannot cross) is skipped up front rather than ever being selected; `/dropzone debugmining` should never show a box sitting on ground the companion cannot open a path into.
- Send a companion at ore more than `MINE_RANGE` (5 blocks) away over open, unobstructed ground and confirm it actually walks over and mines it, not just ore it happens to already be standing next to - this specifically exercises the pathfinding-based branch of reachability that every current GameTest only ever exercises via the short-range eye-distance shortcut, mirroring Wood Cutting's own equivalent check below.
- Verify `/dropzone debugmining` toggles on/off, tracks the highlighted target as the companion selects a new one, turns red after a couple of seconds of failing to close the distance, and clears the moment the target is mined, abandoned, or the job stops.
- In a real generated world (not a GameTest structure), verify moving through an ore-sparse area with Mining enabled does not produce a visible stutter when the companion exhausts its Search Radius and finds nothing.

### Wood Cutting: Scout

- Enable Wood Cutting with an allowed log within Search Radius and an axe in the hotbar; verify the companion walks to it, equips the axe (without disturbing an already-equipped better one), chops it, and the log lands in cargo rather than the hotbar.
- Place a multi-block-tall trunk and verify the companion chops every connected log one at a time going straight up, not just the one it first targeted, and that this continues even once the higher logs are well outside the range that gated the very first chop.
- Verify leaves are never broken, before, during, or after a trunk is fully felled.
- Verify the Wood Cutting whitelist/blacklist chip pickers actually gate target selection: a blacklisted log type is skipped even when reachable, and once a whitelist is set only its log types are considered - including for every log up a trunk, not just the first.
- Verify wood cutting with `mobGriefing` disabled never chops anything; re-enabling it resumes chopping without any other change.
- Verify the Search Radius slider changes how far the companion will look from its current position for a new tree to start on, the same way Mining's own Search Radius slider does.
- In a real generated world (not a GameTest structure), verify moving through a tree-sparse area with Wood Cutting enabled does not produce a visible stutter when the companion exhausts its Search Radius and finds nothing.
- There is no debug overlay for Wood Cutting yet. Selecting the Wood Cutting category on a Work Site marker now enables the Grove task automatically - see the next section.
- On a fresh companion, confirm the Wood Cutting card shows Free-Roam Wood Cutting *off* and that the companion ignores every tree outside a Grove Work Site even with the job enabled and an axe in the hotbar; it must still claim and work a Grove normally. Turn the toggle on and confirm it starts felling loose trees within Search Radius; turn it off again and confirm it stops after the current tree.

### Wood Cutting: Grove Work Site

- With the marker's Job set to Wood Cutting, confirm the screen shows Grove Width, Grove Length, and the three offset fields, plus a Show Preview toggle - there is no nested task selector, unlike Mining. Toggling Show Preview draws a single flat, translucent plate at the footprint's own position and height rather than a tall box; changing any field updates it live.
- Plant a small cluster of trees inside a configured footprint (varying heights and at least one multi-log trunk) and, with a companion at Home, Wood Cutting enabled, and cargo holding an axe, verify it claims the site, walks to and fells every tree rooted inside the footprint - including climbing each one's full height - and ignores any tree whose base sits outside the footprint even if its canopy overhangs the boundary.
- Stock cargo (not the hotbar - a sapling left in a hotbar slot is invisible to the replant check, matching how Branch/Quarry material withdrawal already only ever looks at cargo) with a matching sapling (e.g. Oak Sapling for an Oak trunk) before felling and confirm one is planted back at each trunk's own base immediately after that trunk finishes falling; empty cargo of sapling material and confirm felling still proceeds normally with nothing replanted.
- Set the companion's own Wood Cutting blacklist to exclude the exact species planted in the grove (or a whitelist that excludes it) and confirm the Grove site fells it anyway - Work Site felling is deliberately unconditional, unlike free-roam Scout chopping.
- Fell every tree in a grove, confirm Claimed By reverts to "Unclaimed," then confirm a companion sent back within Work Radius does not get stuck repeatedly claiming and releasing the same empty plot - it should simply stay unclaimed until something regrows. Plant a fresh tree afterward and confirm the same site becomes claimable and gets worked again, since a Grove is never marked permanently complete the way Quarry is.
- Place a marker, leave its footprint empty of any grown tree, and confirm with `/dropzone debugpath` or plain observation that the site's Claimed By never flickers between a companion's name and "Unclaimed" - it should simply never show as claimed at all while nothing is fellable.
- Confirm Mangrove trees and Nether stems (Crimson/Warped) still get felled normally by a Grove site but are never replanted - this is a known, deliberate gap (Mangrove Propagules and fungus don't plant like an ordinary sapling).
- Strip the bark off a trunk's base log (right-click with an axe) before the companion reaches it, then confirm felling that trunk still replants the correct sapling species from cargo - the stripped variant must resolve to the same sapling as its unstripped form.
- Fell a tree so a sapling lands in cargo, then let a between-job break run its normal chest-deposit trip before the companion returns to fell another tree. Confirm the sapling is still in cargo afterward (and still gets planted at the next trunk's base) while any logs from the same haul are deposited into the chest as usual. Then disable Wood Cutting entirely and confirm a sapling already sitting in cargo *does* deposit on the next break - the reservation must not turn into permanent hoarding once the job that wants the sapling is off.
- With a companion mid-fell on a claimed Grove, wait through several `CompanionHomeWanderGoal` re-evaluation windows and confirm it keeps working the tree instead of wandering off - it must recognize a Wood Cutting claim the same way it already recognizes a Mining one.
- Before assuming a companion won't work a Grove is a bug, verify the two prerequisites that have nothing to do with the marker at all: Behavior tab Mode must actually be Home (a freshly claimed companion defaults to Wander), and Wood Cutting must be checked on in the Work tab (it defaults off). The Behavior tab's own Mode row now displays "Home" correctly when that's the real state; if it ever shows a different value while the label still reads "Mode (Home)", that mismatch is itself the bug to fix, not the Grove logic.
- With a companion actually in Home mode, click its Mode row to open the picker and confirm none of Follow/Stay/Wander shows as pre-selected - Home isn't one of the picker's options, so none of them should highlight as if it were the current mode.
- Send a companion at a tree more than `CHOP_RANGE` (5 blocks) away over open, unobstructed ground and confirm it actually walks over and fells it, not just trees it happens to already be standing next to - this specifically exercises the pathfinding-based branch of reachability that every current GameTest only ever exercises via the short-range eye-distance shortcut.

### Farming: Field Work Site

- With the marker's Job set to Farming, confirm the screen shows a Crop row (an item-icon slot showing the currently configured crop's seed/produce icon and name, not plain text), Field Width, Field Length, and a Show Preview toggle - there is no nested task selector (matching Wood Cutting's own single-task shape) and, unlike every other Work Site task, no offset fields at all. Click the Crop row and confirm it opens a searchable icon grid (every registered `CropBlock`, e.g. Wheat/Carrots/Potatoes/Beetroot plus any modded crop present) rather than a plain text list; type in the search box and confirm it filters live, and confirm picking one closes the picker and updates the row's icon/name immediately. Toggling Show Preview draws a single flat, translucent plate exactly like Grove's own, but centered on the marker itself rather than projecting away from it - confirm the plate surrounds the marker symmetrically on every side rather than sitting entirely in front of it, and that the marker's own position sits at the dead center. Confirm the plate sits at the same height as the ground the marker is visibly resting on, not floating one block above it - a real, previously-shipped bug (the footprint used the marker's own block position as ground level instead of the block below it, which is where a marker placed by right-clicking the top of the ground actually ends up standing) made every column scan check open air and left the companion doing nothing at all despite an otherwise-correctly-configured field. There is no Free-Roam toggle for Farming at all, since no free-roam scan exists to disable.
- Till a small patch of dirt or grass by hand next to a water source, plant one crop by hand, then place a marker so the footprint covers both that tile and at least one still-bare dirt tile. With a companion at Home, Farming enabled, and a hoe in cargo, confirm it claims the site, tills the bare dirt into farmland, and eventually plants that same configured crop there too.
- Let a planted crop grow to maturity (or place one directly at max age for a faster check) and confirm the companion harvests it and immediately replants the same species at that exact spot, without walking away in between.
- Plant a *different* crop species than the marker's configured one somewhere inside the footprint (fully grown) and confirm the companion leaves it completely alone - never harvests it, never claims the site over it alone - while still working its own configured crop elsewhere in the same footprint.
- Set the companion's own Farming whitelist/blacklist chips to something that would exclude the marker's configured crop entirely and confirm the site is still worked exactly as if they were unset - a Field Work Site's own configured crop always wins, mirroring Grove ignoring Wood Cutting's whitelist/blacklist.
- Empty the companion's hotbar and cargo of any hoe with only bare tillable ground in the footprint (nothing harvestable or plantable) and confirm the site reports nothing to do rather than the companion walking to and standing on the untillable tile - a missing hoe now skips a till candidate at selection time instead of targeting it and stalling on arrival. With both an untilled tile and a harvestable/plantable one in the same footprint, confirm it works the harvest/plant instead while the hoe is missing. Add a hoe and confirm it picks up the till on the very next evaluation rather than waiting out the unrelated 15-second failed-target cooldown, since skipping it for a missing hoe never records a failure.
- Confirm harvesting a mature crop never requires or damages any particular held item - a companion holding nothing, a sword, or anything else in its main hand should still harvest normally.
- Empty cargo of the configured crop's seed/planting item entirely and confirm bare farmland stays bare (nothing gets planted) rather than the companion stalling or repeatedly retrying the same tile every tick.
- Fell/harvest every currently-ready crop in a footprint, confirm Claimed By reverts to "Unclaimed," then confirm a companion sent back within Work Radius does not get stuck repeatedly claiming and releasing the same fully-tended plot - it should simply stay unclaimed until something becomes actionable again (a crop matures, or a tile becomes tillable/plantable).
- With a companion mid-till/plant/harvest on a claimed field, wait through several `CompanionHomeWanderGoal` re-evaluation windows and confirm it keeps working instead of wandering off - it must recognize a Farming claim the same way it already recognizes a Mining or Wood Cutting one.
- Empty cargo of the field's seed entirely, but stock the assigned home chest with some, and confirm the companion walks to the chest, withdraws, returns, and resumes planting - rather than stalling on the bare tile the way it would with no chest assigned or an empty one (confirm that fallback still leaves the tile bare rather than erroring). Confirm the site stays claimed the whole round trip - the "Claimed By" status should not flicker to "Unclaimed" and back while the companion is walking to or from the chest.
- With no home chest assigned at all (or one that's assigned but also lacks the seed) and a bare tile waiting to be planted, watch "Claimed By" across several ten-second withdraw-cooldown cycles and confirm it stays claimed by the companion the whole time rather than flickering to Unclaimed and back once per cycle.
- With an assigned chest that's a real vanilla Chest, confirm it visibly opens (lid swings up, chest-open sound) the moment the companion arrives to withdraw seeds, stays open briefly, then closes (chest-close sound) before the companion walks off - not an instant flicker. Repeat with a Barrel assigned instead and confirm the same open/close (a plain door-swap, no smooth lid animation - that's correct, matching how a real barrel looks) with barrel-specific sounds. This same open/close should also be visible on Mining's own Branch/Quarry staircase-material trips and on the ordinary between-job break deposit - confirm at least one of those still animates too, since all three now share the same `homebase/ChestTripController` mechanism.
- Interrupt a chest visit mid-hold in each of these ways and confirm the lid always closes rather than staying open forever: switch the companion's Mode away from Home while it's on a between-job break with the lid open; reassign or clear the companion's home chest via the Companion screen while a Mining/Farming supply trip has the lid open; release/dismiss the companion outright mid-visit. Also send two companions sharing the same assigned chest so their visits overlap, and confirm neither companion's departure closes the lid while the other is still there.
- Send a companion at a tillable tile or a mature crop more than 5 blocks away over open, unobstructed ground and confirm it actually walks over and works it, not just a tile it happens to already be standing next to - the same pathfinding-based reachability check every other job's own GameTests can only exercise via the short-range eye-distance shortcut.
- Harvest a crop with an between-job break configured to trigger immediately afterward (short Break Duration, or interrupt mid-action with combat) and confirm a seed reserved for replanting is not swept into the assigned chest before it gets used - mirroring the sapling-reservation check already covered under Wood Cutting.
- Reconfigure a claimed field's Job away from Farming (or change its Crop) while a companion is actively working it. Confirm the companion stops working it *and* the site's Claimed By reverts to "Unclaimed" immediately, mirroring every other Work Site task's mid-work reconfiguration behavior.
- Place a field over natural, ungroomed terrain (real grass/ferns/flowers still standing, nothing pre-tilled) and confirm the companion tills straight through the vegetation rather than skipping every tile that has anything growing on it - it should clear the grass as part of tilling, not stall waiting for bare dirt that never existed. Confirm it still fully tills every reachable tile before it starts planting or harvesting anything - watch a field with both untilled ground and an already-mature crop in it at the same time and confirm the untilled ground gets worked first.
- With the companion mid-till, place a genuine block (not a plant) on one still-untilled tile inside the footprint - a fence, a sign, anything solid. Confirm the companion permanently skips only that one tile and keeps tilling/planting/harvesting the rest of the field around it, rather than getting stuck retrying it or stalling the whole field.

### Fishing: Fishing Hole Work Site

- With the marker's Job set to Fishing, confirm the screen shows only the read-only "Water Needed: 3x3 open water, minimum" hint and no other fields - no offsets, no task selector. Place a marker within Work Radius of a genuine 3x3-or-larger patch of open water source blocks and confirm a Home-mode companion with a rod claims it; place one near only a 2x2 puddle or a patch with any flowing (non-source) water in it and confirm it is never claimed.
- Confirm the companion walks to dry ground at least a few blocks back from the water's edge to cast, never into the water itself and never standing right at its lip - this was a real reported bug (the companion originally waded in to cast) fixed twice, first to stand on dry ground at all, then to stand further back once that was confirmed working.
- Confirm you can actually see a fishing line and bobber rendered from the companion's hand out to a point in the water while it's fishing, and that the bobber visibly dips/bobs - the underlying hook is server-authoritative either way, but this is what confirms the client-side rendering (a separate system from the mechanic itself) is actually working, not just assumed.
- Watch a full cast through to a catch and confirm the catch lands in the companion's cargo (not the assigned chest directly) and the rod's durability visibly drops over repeated casts.
- Break the equipped rod down to nothing with no spare in the hotbar but a spare rod in the assigned chest, and confirm the companion walks to the chest, withdraws and equips a rod (lid opens/closes like every other chest visit), and resumes fishing - then repeat with no spare anywhere and confirm it visits the empty chest once and then waits there rather than commuting back and forth to the water every retry.
- Assign a companion to a Fishing Hole with no rod equipped and none in the assigned chest either, before it has ever walked toward the water at all, and confirm it heads straight for the chest first - this was a real reported bug (the companion always walked all the way to the pond, failed to cast, walked to the chest, found nothing, and walked straight back, forever) fixed by checking for a rod before committing to the walk out to the fishing spot rather than only after arriving.
- Drain a claimed hole below 3x3 (or wall off part of it) while the companion is actively fishing it and confirm the site releases and reports Unclaimed once the water no longer qualifies, without the companion getting stuck.
- With a companion mid-cast at a claimed hole, wait through several `CompanionHomeWanderGoal` re-evaluation windows and confirm it keeps fishing instead of being yanked away to wander - it must recognize an active Fishing claim exactly like a Mining, Wood Cutting, or Farming one.
- Set a short Break Duration and the smallest Job Timer (5 minutes) with breaks enabled, and confirm that after roughly 5 minutes of continuous fishing the companion actually stops, deposits its cargo at the assigned chest (if one is set), and wanders around home for the break's duration before resuming - not standing motionless through the break, and not fishing indefinitely past the timer.

### Fishing: Opportunistic Follow/Wander (#38)

- With Fishing enabled and its field set to Auto, a rod equipped, and the companion actively Following you, walk within Idle Radius of a genuine 3x3 patch of open water and confirm it breaks off from Following to cast, then resumes Following once done (or once the water stops qualifying) - never wandering off past Idle Radius chasing water, and never abandoning a catch mid-cast just because you keep walking (confirm it does eventually catch up once it finishes).
- Repeat in Wander mode: confirm the companion casts opportunistically when qualifying water is within Idle Radius, and that it never leaves the wander anchor's configured Wander Radius to reach it - if the only qualifying water is outside that radius, confirm the companion simply does not fish it rather than breaking the boundary.
- Switch the field from Auto to Manual while a companion is actively opportunistic-fishing in Follow or Wander mode and confirm it stops immediately; switch back to Auto and confirm it resumes on its own next tick with no further input.
- Switch the companion's Mode to Home while it is opportunistically fishing and confirm it stops that behavior cleanly (no stuck cast, no lingering line) and that a claimed Fishing Hole Work Site, if any, can take over normally instead.
- Confirm a catch while Following/Wandering lands in the assigned chest immediately (not cargo, unless no chest is assigned) and that this never triggers or interacts with the between-job break status shown on the Work tab - that mechanic is Work-Site-only.
- With Fishing enabled but no rod equipped anywhere on the companion, confirm it never attempts to cast while Following/Wandering and never walks off toward a chest to fetch one either - unlike the Work Site path, opportunistic fishing only ever uses a rod that's already equipped.
- With both a claimed Fishing Hole Work Site (Home mode) and Auto opportunistic fishing enabled, confirm they never run at the same time - switching Mode is the only thing that hands control from one to the other, and there should be no visible overlap or flicker at the transition.

### Husbandry (#19)

- Place a Husbandry marker with a cow, sheep, and chicken inside its Pen Width/Length footprint (toggle Show Preview to check placement, not just eyeballing it), all five toggles on, and confirm the marker gets claimed once there's real work, releases again once there is none, and re-claims automatically once something changes (an animal wanders in, wool regrows).
- Multiple ranches, queue behavior: place two Husbandry markers (e.g. one stocked with chickens, one with cows), each with its own animals inside its footprint. With both unclaimed and both already needing attention, confirm the companion claims whichever became ready *first*, not necessarily whichever is nearer - if unsure which became ready first, feed/shear-ready one species before spawning the other's animals to control the order. With the companion already mid-task at ranch A and ranch B sitting ready nearby, confirm it finishes everything currently queued at ranch A (every ready animal, not just one) before ever moving to ranch B - it should never abandon a partially-fed breeding pair to go check on ranch B. Once ranch A settles to nothing but routine Milk upkeep, confirm the companion moves on to ranch B's queued work on its own, no button required. Separately, each marker's Assign Companion button should still work as a manual override - confirm the claim sticks on the very next evaluation and Release Claim plus a fresh Assign Companion elsewhere actually moves the companion.
- Collect Milk: confirm a companion with an empty bucket in cargo walks to an adult cow, comes away with a milk bucket in cargo, and can repeat immediately on a second cow with no cooldown of any kind; confirm a baby cow is never targeted.
- Shear Wool: confirm shears already in the hotbar get used directly with no chest trip; confirm a freshly-sheared sheep is skipped until it eats grass and regrows wool on its own (this can take a while - don't mistake "still sheared" for a bug); confirm a missing shears anywhere on the companion skips Shear Wool for that pass without ever heading toward the chest, unlike a missing bucket.
- Collect Eggs: drop an egg near a chicken and confirm the companion walks over and it disappears into cargo; then remove any loose eggs and confirm the companion instead stands near a chicken briefly and one appears on the ground shortly after (the forced-lay fallback), rather than waiting out several real-world minutes.
- Breed Animals: with two adult cows (no wheat needed in hand, just in cargo or the chest) and nothing else eligible, confirm the companion feeds one, then the other, both showing heart particles, and a calf eventually appears with no further input; repeat once for a species pairing that needs a different feed item (e.g. two pigs with carrots) to confirm the per-species item mapping. Confirm a lone cow with no mate is never fed at all (no wasted food) and that a cow still on its post-breeding cooldown is skipped even though it's a full adult. With Auto-Slaughter also on and the population above threshold, confirm breeding and slaughter don't fight each other into a stall.
- Auto-Slaughter Surplus: stock a pen well above the configured threshold across multiple species (cows, sheep, chickens, pigs, rabbits) and confirm each species independently converges to exactly the threshold count, never below it, with drops from each kill landing in cargo. Confirm a mooshroom mixed in with surplus cows is never touched. Name-tag one animal and lead-tie another, both above threshold, and confirm neither is ever the one killed, and that the pen can legitimately stall above the numeric threshold once only protected animals remain - that's correct, not stuck.
- Confirm milking withdraws a stack of buckets from the assigned chest when cargo runs dry, the same lid-open/close animation every other job's chest trip already has, and resumes milking automatically once resupplied. Confirm the same trip also drops off anything already gathered (milk, wool, eggs, raw food/fish, whatever a slaughter dropped) rather than only ever pulling buckets out - and confirm this actually lands in the chest even when the assigned chest is a double chest, not just a single one. With Breed Animals on, confirm wheat/carrots/wheat seeds carried for feeding are never swept into that same deposit (they should stay in cargo indefinitely, not get walked back to the chest) - only excess beyond what breeding could plausibly use would be a bug if this ever needs revisiting.
- With a companion mid-task in a pen, trigger combat (a nearby hostile) and confirm it breaks off cleanly, then resumes the same pen afterward rather than losing its claim or reporting a brand new one.
- Two companions, two separate pens close enough that their Pen Radii could plausibly overlap: confirm neither ever double-acts on the same animal (double-shears, double-slaughters past the threshold) even if both target it in the same window.

### Crafting: Workshop Work Site

- Place a Work Site marker, set its Job to Crafting, and confirm the screen shows a "Workbench" status row, Show Preview, and a Bills list ("No bills yet" at first) with an Add Bill button - no size or offset fields - and that the card is a little wider than every other category's, so a bill's item name still reads next to its controls. Toggle Show Preview and confirm a 7x7x5 box centered on the marker; put a crafting table anywhere inside it and confirm the marker becomes claimable, then move the table just outside the box and confirm the companion stops working it (and never claims it) rather than walking to a table it cannot use.
- On the marker screen click Add Bill and confirm the picker lists craftable items only (sticks, chests, cake, tools - but no tipped arrows, suspicious stew, or dyed leather, which only have special recipes) and that typing filters it live. Add a stick bill, confirm the row shows the icon and name, a "Do times" button that toggles to "Until have," -/+ steppers (shift for ten at a time, clamped to 1..999), and a red remove button; add six or more bills and confirm the list scrolls with the wheel (thin scrollbar on the right) and keeps its scroll position when a count is clicked; close and reopen the screen, then save and reload the world, and confirm the bills are unchanged. Open a Home-mode companion's Work tab and confirm the Crafting card only enables the job and points at the marker - there is nothing to edit there.
- With planks in the assigned chest and a "Do 8 times" stick bill on the marker, and Crafting enabled on a Home-mode companion within Work Radius: confirm the companion opens the chest (lid animation), walks to the table, swings once every second and a half or so per craft with a pickup sound, then returns and deposits the sticks in the chest, and that the bill disappears from the Work tab once its count is met. Confirm a bill for more items than one batch makes (e.g. 100 sticks) runs as several supply/craft/deliver batches with the count decreasing on the tab between them.
- Set an "Until have 16" torch bill with coal and sticks in the chest: confirm the companion crafts until the chest holds 16 torches and then stops, that the bill stays on the tab, and that taking a stack of torches out of the chest makes it craft again on its own.
- Empty the chest of every ingredient with a bill outstanding: confirm the companion does *not* stand at the table or pace to the chest, but instead drops the Workshop claim and goes to its next enabled job (or wanders/sleeps if it has none), and that it returns to crafting on its own within about thirty seconds of the materials being put back. Confirm the same for a bill whose recipe needs an item that exists in the world but is not in this companion's chest - only the companion's own assigned chest counts as a source in this slice.
- Bill a cake with three milk buckets, sugar, an egg, and wheat in the chest: confirm the cake *and three empty buckets* end up in the chest afterward.
- Mixed planks: with a stick bill and a few oak plus a few birch planks in the chest, confirm the companion uses whichever it has rather than refusing, and that a recipe needing a specific plank type (a birch boat, say) still only consumes birch.
- Put a chest, a furnace, and the crafting table in a row (the layout that prompted the rule) and confirm the companion stands on open ground *directly* beside the chest to supply and beside the table to craft - within a block, facing the chest while the lid is open, never stopping a block or two short of it - never on the chest lid, the furnace, or the table - and that a plain stone block beside the table is acceptable footing while a furnace top never is. Wall the chest in on every side and confirm it still gets used from on top rather than never at all. Confirm the same for every other chest trip (a between-job deposit, a Farming seed fetch, a Mining resupply): the companion opens the lid from beside the chest.
- Place two Workshops in range, the nearer one with no bills and the farther one with a stick bill, and confirm the companion walks past the empty one and claims the one with work.
- Two companions sharing one Workshop with bills for the same item: confirm only one claims the table at a time, that the other picks it up when the first yields at a checkpoint or finishes, and that neither ever stands idle at a claimed table.
- With a companion mid-craft, trigger combat (a nearby hostile) and confirm it breaks off, keeps the Workshop claim, and resumes the same batch afterward. Give it a higher-tier job with real work and confirm it finishes the current batch (never mid-craft), deposits, and only then switches.

### Storehouse

- Place a Work Site marker and set its Job to Storehouse: confirm the page shows Storehouse Width/Length/Height, a Receive Deposits toggle (on by default), Show Preview, and a Containers row, and no Claimed By / Assign Companion rows. Toggle Show Preview and confirm the box is centered on the marker, reaches one block below it, and rises the configured height. Place chests, a double chest, and a barrel inside and confirm the Containers count matches (a double chest counts once); a furnace inside must not count. Reload the world and confirm the settings and the toggle survive.
- With a companion whose own chest is empty and a storehouse chest holding planks, give a Workshop a stick bill and confirm the companion walks to the storehouse chest for the planks (lid animation there, not at its own chest), crafts, and delivers the sticks back to the storehouse. Turn Receive Deposits off and confirm the next batch's sticks land in the companion's own chest instead. Fill every storehouse chest completely and confirm deposits fall back to the own chest rather than stalling.
- Put sticks in the companion's own chest and coal only in the storehouse, bill torches, and confirm one supply trip that visits both chests in that order before crafting.
- Empty a farmer's own chest of seeds and put seeds in the storehouse: confirm the farmer fetches them from the storehouse. Do the same for a Grove's saplings, a Fishing Hole's spare rod, a pen's buckets or breeding feed, and a Branch or Quarry's cobblestone. With the item nowhere at all, confirm the companion does not walk to an empty chest and instead waits (about ten seconds between checks).
- Between-job breaks: with a receiving storehouse in Work Radius, confirm the break deposit goes to the storehouse; convert the storehouse back to a job (pick Mining) and confirm the next deposit goes to the own chest again and that the marker is offered as a Mining site once more.
- On a server, confirm a storehouse placed by another player is ignored by your companions.

### Site-local chests and tool replacement

- Put a chest with seeds within 4 blocks of a Field marker and none in the farmer's own chest or the storehouse: confirm the farmer fetches from the field's chest. With seeds in all three, confirm the field's chest is used first, the own chest second, the storehouse last (empty each in turn).
- Put a chest of planks beside a Workshop marker and none anywhere else: confirm a stick bill is planned and supplied from that chest.
- Take a wood cutter's axe away and put one in the storehouse: confirm the job still shows work, the companion walks to the storehouse, comes back with the axe in its hotbar, and only then starts felling. Put two axes in with different wear and confirm the fresher one is taken. Remove every axe and confirm the job reports no work and the companion does not walk anywhere.
- Same for a Scout miner with a pickaxe in storage, and for a farmer with a hoe (harvesting and planting continue either way; tilling waits for the hoe).
- Add an "Until you have 1" iron axe bill to a Workshop with the materials in the storehouse, let a wood cutter wear its axe out, and confirm the crafter replaces the spare after the wood cutter takes it.
- Break the tool's chest while a companion is walking to it and confirm it gives up cleanly and retries about ten seconds later.

### Courier and Stock rules

- Open any job-site marker (a Field, say) and confirm a "Stock (Courier)" section with an Add Stock Rule button; a Storehouse page must not have one. Add a wheat seeds rule, confirm the row has -/+ steppers and a remove button but no Do-times/Until-have button, that the default count is 16, and that the rules survive closing the screen and reloading the world.
- Enable Courier on a Home-mode companion, put seeds in the storehouse and a chest beside the Field marker, and confirm the Courier walks to the storehouse, picks up exactly the shortfall (up to a stack), delivers it to the field's chest, and then reports no work until the chest drops below the rule again. Pre-fill the field chest with part of the count and confirm only the difference is delivered.
- Two Couriers, one rule: confirm only one of them takes it and the other idles or does other jobs; give the marker two rules and confirm each Courier takes one.
- Remove every chest beside the marker, or empty the storehouse of the item, and confirm the Courier reports no work rather than walking anywhere.
- Kill a Courier mid-delivery (or teleport it away and disable the job) and confirm another Courier picks the rule up within about a minute (the claim expires after 1200 ticks).
- Hauling: put cobblestone and a few saplings in a wood cutter's assigned chest with a receiving storehouse in range and no stock rules anywhere; confirm the Courier walks to that chest, takes the cobblestone but not the saplings, and drops it in the storehouse. Move the same chest to within 4 blocks of any job marker (or inside the storehouse box) and confirm it is left alone. Turn "Collect Companion Chests" off on the Courier card and confirm hauling stops while stock deliveries continue. On the Storehouse marker's page confirm a "Never Collect (Courier)" chip grid that starts with seeds, saplings, and bone meal, that its "+" opens a picker that can search every item in the game, that wheat seeds in a non-farmer's chest stay put because of it, that removing the chip makes them haulable on the next pass, and that adding carrots stops carrots being hauled; reload the world and confirm the list persists. The Courier's own card has no list.
- The full loop: a Field with a "keep 32 wheat seeds" rule, a farmer reading that chest, and a Storehouse the farmer deposits harvests into. Confirm the farmer never walks to the storehouse for seeds while the Courier keeps the field chest topped up.

### Work Site markers

- Place a Work Site Marker and verify its facing matches furnace/chest placement convention (the block's front points back toward the player who placed it).
- Right-clicking a site you placed opens the Work Site screen; right-clicking one someone else placed shows the "Only the player who placed this Work Site can configure it" message instead and does not open anything.
- In the screen, changing Job to Mining reveals the nested Mining Task field; changing it away hides that field again. Verify both selections survive a world save/reload.
- Claim status shows "Unclaimed" with no companion holding the site, and the claiming companion's name once one does; Release Claim only appears while claimed and clears the claim immediately (verify from a second client that the change is visible there too, confirming the block-entity sync path).
- Breaking the marker drops itself as an item.
- With Job set to Mining and Mining Task set to Tunnel, the screen shows six numeric fields (Width, Height, Length, Forward/Side/Vertical Offset), each with a typeable box and up/down stepper triangles, and a Show Preview toggle; switching Mining Task away from Tunnel (or Job away from Mining) hides all of it, and switching back shows the same values you left it at. Click into a field and type a number directly - it should apply as you type; the stepper triangles should look identical to each other (mirrored, not the mismatched glyphs an earlier pass had).
- Toggle Show Preview on: a translucent box should appear in the world at the marker's position and facing, sized and positioned by the current field values. Change a value (typed or stepper) and confirm the box updates live without closing the screen. Toggle it off and confirm the box disappears; reopening the screen later should remember whether it was left on.
- With Show Preview on, confirm a semi-transparent blue grid appears on every face of the box - both ends (dividing Width x Height), the top/bottom (dividing Width x Length), and the two long sides (dividing Height x Length) - and that this holds from every viewpoint: approaching from outside, standing inside mid-dig, and looking back out through the entrance. Changing any of the six fields should redraw the grid to match immediately.
- Set Width and Height to small, easy-to-count values (e.g. both 3) and confirm the translucent fill's own outer surface lines up exactly with the grid's outermost lines - not a block bigger in any direction. This is the fix for a real, long-standing bug where the fill rendered one full block larger than the actual dig volume in every dimension; if it ever regresses, the fill will visibly bulge past the grid instead of matching it exactly.
- Confirm the preview box extends away from the marker in the direction it was placed facing (not back through the placer), starts at least one block clear of the marker itself (not overlapping it), and that Side/Vertical offsets can go either direction.
- With a companion at Home, Mining enabled, and a claimable Tunnel Work Site within its Work Radius, verify the companion travels to and digs the tunnel exactly matching the previewed box - including any ore encountered along the way - collects everything mined into cargo, and prefers this over wandering off to free-mine ore elsewhere. Once the tunnel is fully dug, confirm the site's Claimed By reverts to "Unclaimed" (the claim releases automatically) rather than staying claimed indefinitely.
- Confirm no staircase or torch placement happens yet - Tunnel always stays level; that behavior is deferred to Branch.
- With a shovel and a pickaxe both in the hotbar, route the tunnel through a patch of dirt or gravel and confirm the companion swaps to the shovel for those blocks, then back to the pickaxe once it reaches stone again.
- Configure a Tunnel long enough to reach ground you have not explored (or that the player isn't standing near), and confirm the companion keeps making progress into it over time rather than stopping partway and reverting to idle/Scout - this specifically exercises `TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK` (the site should stay claimed and resume once that ground loads), which cannot be covered by a GameTest since the test server's surrounding world stays loaded well past any length this mod allows.
- In the companion's Work tab, Mining now shows a "Free-Roam Mining" toggle. With it off, verify the companion ignores loose exposed ore nearby but still travels to and works a claimable Tunnel Work Site; with a Work Site claimed and in progress, verify toggling it off mid-dig does not interrupt or release that claim.
- Place a Tunnel site so the dig runs into a hill or rise (not flat, open ground). Confirm the companion walks in through the tunnel mouth and advances through it normally, rather than climbing up onto or around the terrain above/beside the tunnel to reach a target from outside - if it ever seems to "mine through a wall" from a position that isn't inside the tunnel, that's this exact bug regressing.
- With Height set above 2, confirm the companion actually clears the top row of the cross-section, not just the floor and middle - it should stand on the tunnel floor and reach up to mine the ceiling rather than skipping those positions and eventually going idle with the site reporting itself unclaimed.
- With Height set to 5 (the maximum), confirm the companion reliably mines the top row specifically - this is the tightest reach margin in the game and was previously unreliable there specifically due to a feet-vs-eye-height reach measurement bug.
- On the way to a Work Site, watch for the companion taking an obviously roundabout route (climbing a hill or staircase-like terrain formation) when a short, flat, direct path is available. This is shared pathfinding code every companion behavior uses, not something isolated to Tunnel - if you see bad routing anywhere (following, combat, home wandering), it's the same underlying issue.
- With Take Breaks enabled and a Tunnel long enough to reach unloaded ground (the same setup as the `BLOCKED_BY_UNLOADED_CHUNK` check above), watch for a repeating "mines for a bit, wanders off toward the deposit chest, comes back, mines again" cycle rather than a single brief pause - that pattern means a blocked-but-still-claimed site is incorrectly releasing job control and triggering a break each time, which should no longer happen.
- Configure a wide and/or tall Tunnel (width and height both at or near their maximum) somewhere with real, varied terrain rather than a flat clearing. Let it run to completion and check every position in the previewed box actually got cleared, especially the far edges/corners and the top row - a single position with an awkward approach angle used to stall permanently and leave a real, visible chunk of solid terrain standing (most often at an edge or the roof) once its approach timed out, silently blocking everything scheduled after it.
- Configure a wide Tunnel and have the companion return to it mid-dig from an unusual angle (e.g. call it back, let it wander, or reload the world) rather than always approaching from directly behind. Confirm it targets whichever uncleared block in the current cross-section is actually nearest to it, not always the same fixed corner of the cross-section regardless of where it's standing.
- Place a Tunnel Work Site somewhere clearly awkward to reach (built into a cliff face, or behind a gap a companion can't cross) and claim it. Check `run/logs/latest.log` for a `"looks unreachable"` warning at the moment of claiming - this is diagnostic only (the claim still proceeds), so also confirm a normal, easily-reached site never logs this warning.
- With a companion in Home mode and Take Breaks off, let it work a Tunnel long enough to run for a couple of minutes uninterrupted. Confirm it never wanders off at random mid-dig - if it does, check `run/logs/latest.log` for an `onLoseControl` line with no corresponding break starting; that means idle Home wandering preempted the claim again.
- Leave `offsetForward` at its default (1) rather than always bumping it to 2+, and let a companion claim and start digging from a real distance (not already standing at the entrance). Confirm it walks up to and mines the tunnel's very first position normally, rather than approaching the marker's own block or timing out there.
- Let a companion fail the same Tunnel position 3 times (an awkward corner works), then either fix the approach (build a step, widen the offset) or let the site release and get reclaimed. Confirm that position becomes minable again rather than staying permanently skipped - it should not still be silently skipped once the site is complete except for that one spot.
- Reconfigure a claimed Tunnel's Job away from Mining (or Mining Task away from Tunnel) while a companion is actively digging it. Confirm the companion stops working it *and* the site's Claimed By reverts to "Unclaimed" immediately, rather than staying claimed for the rest of the 5-minute timeout.

### Branch geometry, preview, and excavation, including the spiral staircase (#33)

- With Mining Task set to Branch, confirm the screen shows all eight numeric fields ("Branch Width/Height/Length", "Tunnel Forward/Side/Vertical Offset", Floor Count, and Branches Per Floor) and a Show Preview toggle; switching Mining Task away from Branch (or Job away from Mining) hides all of it, and switching back shows the same values you left it at. There is no separate depth setting - the shaft's own length is computed automatically.
- Raise Branches Per Floor above 1 and confirm each additional mirrored branch pair appears further down the shaft than the last, always exactly 2 blocks past the previous pair's own far edge - never overlapping, and never closer or farther apart regardless of Branch Width. Confirm the cyan shaft's far end automatically extends to reach exactly the last branch pair, with no gap and no overhang past it, every time you raise or lower Branches Per Floor. Confirm Branch Width does the same - widening it should push the shaft's far end out to match, without needing to touch any other setting.
- With Floor Count at its default (1) and Show Preview on, confirm the preview shows the 3x3 vertical shaft (cyan) plus one mirrored pair of branch tunnels (green) extending in opposite directions further down the shaft, and no staircase column (a single floor has nothing to descend to). At Floor Count 1 the shaft and branches can be the same height and end up flush - that's expected, not a bug; the color difference is what tells them apart at this floor count, not their shape.
- Raise Floor Count above 1 and confirm a separate cyan shaft chamber AND a mirrored green branch pair both appear at every floor, each floor's chamber and branches separated from the next floor's by a real 2-block gap (not flush against it, and not one single shaft box spanning the whole height) regardless of Branch Height, and an amber 3x3 staircase column appears attached to one side of the shaft, spanning continuously across every floor with no gaps of its own (it's the only thing connecting the floors) right next to the entrance (not overlapping the marker, and not out at the far end of the shaft). Change Floor Count live and confirm the preview updates immediately without closing the screen.
- Confirm the staircase column sits at the identical horizontal position relative to the shaft on every floor - sight down the shaft from directly above and verify the column doesn't drift or step sideways floor to floor.
- Leave Tunnel Forward Offset at its minimum and confirm the staircase never overlaps the marker block - it should sit beside the shaft's entrance, not stacked between the entrance and the marker.
- Change Branch Width/Height/Length while Branch is selected and confirm both branch tunnels on every floor resize together, matching Tunnel's own per-field behavior; the shaft's footprint should stay a fixed 3x3 regardless.
- Confirm every box in the Branch preview (shaft, each branch, the staircase column) shows the same all-six-faces semi-transparent grid Tunnel's preview does, in its own color, correctly from outside, from inside any branch, and from inside the shaft looking up or down.
- With a companion at Home, Mining enabled, and a claimable Branch Work Site within its Work Radius, verify the companion travels to and digs the shaft chamber and both branch tunnels on the first floor, matching the previewed boxes.
- With Floor Count above 1, confirm the companion does *not* move on to the next floor's shaft once the first floor's own shaft and branches are cleared - it should immediately start carving and building that same floor's own segment of the staircase instead (Claimed By stays showing this companion), and only *after* that segment finishes does it walk down and start digging the next floor's shaft and branches. The staircase's own 3x3 footprint is the *only* place a floor is ever dug through now - confirm the natural floor between one floor's shaft and the next stays completely solid and untouched throughout the entire build, with no separate hole appearing anywhere else.
- Watch each floor's own staircase segment get built: confirm it carves out the previewed amber column and fills it with a spiral - one solid step at a time cycling around a solid central pillar, using every one of the 3x3 footprint's 8 surrounding cells in sequence (not skipping the diagonal corners) before repeating - and confirm every step is a plain block, never a sloped stair shape, even where cobblestone would normally have one. Confirm you can actually walk the finished spiral yourself, floor to floor, stepping around the pillar the whole way down, without getting stuck.
- Confirm the staircase is built out of cobblestone by default when the companion is carrying any (check cargo before and after - the count should drop as each floor's segment goes up). Empty the companion's cargo of cobblestone specifically (deposit or otherwise remove it) partway through a build and confirm it switches to building with whatever *other* solid block it's carrying the most of instead, rather than stalling.
- Empty the companion's cargo of every usable building block entirely mid-build (with a Home Chest assigned and stocked with cobblestone or another solid block). Confirm the companion travels to the chest, picks up material, returns, and resumes that floor's segment exactly where it left off - without releasing the claim or skipping ahead to a different floor in the meantime. With no Home Chest assigned (or an empty one), confirm it simply waits, still holding the claim, rather than repeatedly trying and failing every tick.
- Only once the *last* floor's own segment finishes does the site's Claimed By finally revert to "Unclaimed" automatically. Then, separately, confirm the site now stays "Unclaimed but genuinely done": send the same or another companion within Work Radius and confirm it does *not* pick this site back up and start redigging or rebuilding anything - a finished Branch site should sit idle forever until you deliberately change one of its settings.
- Change one of the finished site's settings (Floor Count, Branches Per Floor, Branch Width/Height/Length, or any of the three Tunnel offsets) and confirm it becomes claimable again immediately afterward - a site is only ever "permanently done" until the player actually asks it to do something different.
- Reconfigure a claimed Branch site's Job away from Mining (or Mining Task away from Branch) while a companion is actively digging *or* building any floor. Confirm the companion stops working it *and* the site's Claimed By reverts to "Unclaimed" immediately, mirroring Tunnel's own mid-dig reconfiguration behavior.
- With a companion actively digging or building floor 2+ of a multi-floor Branch site, reduce Floor Count to below the floor it's currently on. Confirm it finishes that floor's own segment (never abandons a build mid-segment) and then completes/releases the site rather than continuing to a floor the new setting no longer calls for. Separately, increase Branch Height (or Width/Length/Branches Per Floor) after an earlier floor has already finished building its own staircase segment; confirm the companion revisits and extends that earlier floor's segment to match instead of leaving it at the old, now-undersized shape. The same pair of checks applies to Quarry with Depth/Width/Length in place of Floor Count.
- Check `run/logs/latest.log` for `[dropzone-branch]`-prefixed claim/scan/approach lines while a Branch site is being worked, confirming they read the same way Tunnel's own `[dropzone-tunnel]` lines do - including a `floor <N> scan` line while digging that floor, a `selected <block> to build the staircase` line the moment a material is chosen, and a `floor <N> staircase scan` line while building that floor's own segment.

### Quarry excavation and perimeter staircase (#35)

- With Mining Task set to Quarry, confirm the screen shows Width, Length, Depth, and the three offset fields, plus a Show Preview toggle; Width and Length should accept up to 16, unlike Tunnel/Branch's own much narrower width cap.
- With Show Preview on, confirm the preview shows one cyan box (the core, inset one cell from every wall) and a thin amber frame tracing all four walls, not just one - the concrete visual check for "spirals around all four inner walls," not a single-wall ramp.
- With a companion at Home, Mining enabled, and a claimable Quarry Work Site within its Work Radius, verify it clears every block in the volume - dirt and stone included, not just ore - one full depth layer at a time before moving to the next.
- Confirm the companion places a plain block (never a vanilla stairs shape) to form one step per layer, and that the step's position visibly walks around all four walls as depth increases rather than staying on one side.
- Fill the companion's cargo completely (junk items are fine) before it starts a Quarry site, or mid-dig if easier, and confirm it heads to its assigned home chest and deposits before continuing, rather than immediately dropping mined blocks on the ground. Then fill the chest too and confirm blocks only start dropping on the ground once neither cargo nor the chest has room.
- Once the last layer's own step is placed, confirm the site's Claimed By reverts to "Unclaimed" automatically, and that a companion sent back within Work Radius does not reclaim and redo a finished Quarry site.
- Check `run/logs/latest.log` for `[dropzone-quarry]`-prefixed lines mirroring Branch's own shape - a `layer <N> scan` line while digging that layer and a `layer <N> staircase scan` line while placing that layer's own step.
- Let a Quarry dig several layers deep, then watch it continue - confirm it never freezes with a repeating identical `"approaching target"` log line, and never falls into a repeating `"became invalid mid-approach"` loop.

### Manual companion assignment

- With a companion currently doing something else (following, wandering, a different job) and within that companion's own Work Radius of an unclaimed Work Site, open that site's screen, use "Assign Companion," and pick it. Confirm it drops what it was doing and starts working that exact site within a second or two, not after the usual ~2s job-check delay stacking with anything else.
- Confirm a companion *outside* the site's Work Radius does not appear in the "Assign Companion" list at all.
- Assign a Mining site with a specific Mining Task (Tunnel/Branch/Quarry) and confirm the companion actually works that task, not just claims the site and idles.
- With no eligible companions in range, confirm the picker shows "No companions in range" rather than an empty or broken list.
- Confirm a companion already mid-combat or retreating does not get yanked into a forced assignment until that's resolved.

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
