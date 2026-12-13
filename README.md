# Dropzone Companion

Dropzone Companion is an early-stage [NeoForge](https://neoforged.net/) mod targeting Minecraft 1.21.1 and NeoForge 21.1.248. It adds a persistent, player-owned humanoid companion that can follow or roam, fight with configurable tactics, carry and equip items, and live at a player-defined home base.

The repository has moved well beyond the original M0-M4 outline that used to be here. The current code includes parkour-aware pathfinding that also opens wooden doors and fence gates and climbs ladders/vines, melee and ranged combat, survival behavior, a two-panel inventory, home dismissal and recovery, home defense, customization, lantern handling, configurable follow/wander distances, a Stay post the companion guards and walks back to, formation following with a grid to arrange it, capped at three followers per player, and a companion that notices, sparingly, when its owner comes back, wakes, or goes to bed, all behind screens that fit any window size and GUI scale down to 320x240. The jar also carries optional integrations for Hackers 'n Slashers, Sophisticated Backpacks, Curios, and Iron's Spells 'n Spellbooks that wake up only when that mod is installed (see Release lines below).

This is still a development project rather than a finished player release. See [Current state](#current-state) for what works and the important gaps.

## Release lines

Until 2026-11-07 the mod shipped as two lines that were never merged into each other. `master` now carries the integration layer as well, and the vanilla-only state stays in its history:

- **Vanilla baseline**: the companion on its own, with no other mods involved. The last vanilla-only commit of `master` is `abde914`. Tags `vanilla-v*` (latest `vanilla-v0.1.0`), jar `dropzone-<version>.jar`.
- **Mod integrations** (what `master` builds now): the same companion plus an optional integration layer that only activates when a supported mod is installed (currently Hackers 'n Slashers 2.0-beta3 with Player Animation Library 1.1.6, Sophisticated Backpacks 3.26.3, Curios 9.5.1, and Iron's Spells 'n Spellbooks 3.16.3). Without that mod the jar behaves exactly like the vanilla baseline. Tags `integrations-v*`, jar `dropzone-<version>-integrations.jar`, which is also the name a build of `master` gets while the classifier stays in `build.gradle`. The `integrations` branch stays at `e9d705d`, an ancestor of `master`.

Both jars carry the mod id `dropzone`, so install one or the other, never both. Builds for each tag are published under [Releases](https://github.com/carnifex38/Minecraft-Dropzone-companion/releases).

## Highlights

[![Dropzone Companion development log](docs/images/dev-log.png)](https://claude.ai/code/artifact/164021c6-d9a9-40c6-8b0c-27e095fb035e)

The [development log](https://claude.ai/code/artifact/164021c6-d9a9-40c6-8b0c-27e095fb035e) is a one-page, scrollable overview of everything the companion does today and what is next. Its source is [docs/index.html](docs/index.html); GitHub can only show that file's markup, not render it, so the link above is a hosted copy kept up to date by hand whenever the source changes.

## Current state

The feature set is broad, but the repository is not release-ready. What works today:

- **Companion basics.** Taming, follow/wander/home modes, parkour-aware pathfinding that opens doors and fence gates and climbs ladders and vines, melee and ranged combat with stances and profiles against hostile mobs that actually notice and attack it (temporarily leaving its Home/Work/Wander boundary to deal with one that attacks from just outside it, and calling in any nearby same-owner companion to help), eating and healing, a real inventory and equipment screen, local skins plus remote Skin URLs, model variants, names, armor visibility, a lantern in the dark, a head that glances at nearby players, focuses on whatever it is fighting, and watches its owner while its options, inventory, or backpack screen is open, standing still for as long as nothing threatens it, and configurable tether and wander distances.
- **Combat under pressure.** Against a pack the companion kites: it keeps three or more pursuers in the band between its own 2.8-block reach and a zombie's 1.4, hits whoever steps into that band first, backs off only when one gets inside 2 blocks, and sprints out through the widest gap between them when surrounded, checking the ground behind it (one-block steps included) before every move; `/dropzone debugkiting` draws the pack outline, the gap, and the reach rings. Ranged attackers such as skeletons never count as pursuers, so a pack of archers is fought rather than backed away from. A per-companion Low Health setting on the Behavior card decides what happens below 35% health: Retreat to heal (only while food is in its hotbar: one flee, one bite, then holding its distance while it regenerates, with a five-second cooldown), Always retreat, or Stand your ground; a companion that is retreating takes half of the damage an enemy deals it; a wounded companion that is not retreating fights carefully and kites even a single zombie. Once its target drops, anything still chasing it is next, in every mode and even just outside its home radius, before it goes back to following or wandering.
- **Allies and enemies.** Your own blows never hurt your own companions (a switch on the Behavior tab's Allies and Enemies screen turns that off), and the same screen holds a list of Allies, players your companions never attack, never fight back against and cannot be hurt by, and a list of Enemies, players they fight like hostile mobs: Aggressive companions go for them on sight, Reactive ones when they come near, Passive ones not at all. The lists are per owner, so they cover every companion you have.
- **Behavior tab at a glance.** A pinned panel at the top of the Behavior tab describes the companion's current stance in a sentence, with its mode, profile and low-health response as chips; below it Mode, Stance, Low Health and Profile each sit in their own box and list every option as a button, the current one ticked. Mode includes Home, which sends the companion home the same way Return to Home does. Hovering any option or setting swaps the panel for a short hint saying what it does, so no choice is hidden in a dropdown or a tooltip. The columns reflow with the window: all four in one row at the usual size and wider, two by two on a narrower window, stacked on a small one.
- **Stay post.** Telling a companion to Stay records the block it stands on as its post. It sits there, but stands up to fight anything that comes within 16 blocks of the post, eats when it is wounded with food in its hotbar, and walks back to the same block afterwards (teleporting onto it if it gets stuck) before sitting again; a target that drifts past the radius is let go rather than chased.
- **Performance and party size.** An AI profiler behind `/dropzone debugprofile`, a cheaper path evaluator with a path-type cache, throttled combat scans, and an in-repo tick-budget audit (`docs/PERFORMANCE_AUDIT.md`) keep horde fights with several companions from dragging the server, and at most three companions follow one player at a time.
- **Home base.** A home position, smart dismissal, death recovery, idle life with real beds (a sleeper wakes at dawn even when its chunk was unloaded all night, and a Summon or Home never leaves it lying on the ground), and defense of the home radius, all working across dimensions - a companion crosses through the Nether or the End on its own to reach a distant owner, a home, or a place to recover. A keybind (default `K`, rebindable in Controls) opens a private list of every companion you own, wherever they currently are, with one-click Summon and Home buttons for each.
- **Formation following.** Followers take their own squares in a 5x5 grid around you - one directly behind, more fanning out along the row - that turns with the direction you walk rather than where you look, stays on your walking level (never over a drop, inside a wall, or on a fence top; dirt paths, farmland, slabs, and carpets all count as floor), and collapses into single file along your own footsteps through bridges, ledges, tunnels, and fenced corners, spreading back out on open ground. A follower keeps its square while you keep moving, settles only once you stand still, and lands straight in its square when it teleports to catch up. The Companion List's Formation button shows every follower on its square and lets you click any square to move the selected companion there, swap two of them, or set one back to automatic.
- **Work jobs.** In Home mode a companion works the jobs enabled on its Work tab, run by a tiered scheduler with a Job Timer and breaks between jobs. Placed Work Site markers say where, and a Work Site Guide on the Work tab shows a new player how to make and use one:
  - *Mining*: Scout mines exposed ore near the companion, and a companion that is following you also mines safe ore within a Following Range of you as you go, if she carries a pickaxe (a toggle, sharing Scout's ore whitelist and blacklist); Tunnel, Branch (with its own spiral staircase), and Quarry (a clear-cut with a perimeter staircase) dig player-sized sites.
  - *Wood Cutting*: fells whole trunks of allowed trees; a Grove site is cleared and replanted indefinitely.
  - *Farming*: a Field site grows one crop (any vanilla or modded crop) and is tilled, planted, harvested, and replanted forever; assigning a marker to Farming puts a block of water in the ground beneath it, and seeds are sown the moment a tile is tilled so it does not dry back into dirt. A farmer plants from seeds in her cargo or her hotbar (cargo first), and one with nothing to do looks at her field once a minute instead of every two seconds.
  - *Fishing*: a Fishing Hole site (what a companion at Home uses), or opportunistic casts while following or wandering on Auto (no marker needed), with a real rod and bobber; the Fishing card's hint says which applies where.
  - *Husbandry*: a pen site with Collect Milk, Shear Wool, Collect Eggs, Breed Animals, and Auto-Slaughter Surplus; several pens are served in turn.
  - *Crafting*: a Workshop site with a crafting table and bills on the marker ("do 10 times" or "until you have 64").
  - *Cooking*: a Kitchen site with a smoker, furnace, or crafting table, and bills on the marker for cooked food (an explicit Fuel list and real smoker and furnace operation with vanilla timing and fuel) and for crafted food such as bread, stews, pies, cookies, and cake (made at the Kitchen's own crafting table); the food is delivered beside the Kitchen.
  - *Smelting*: a Smelter site with a blast furnace or furnace and bills for anything a smelting or blasting recipe makes that is not food (ingots, glass, stone, bricks, charcoal, terracotta, dyes, nugget recycling). Ores go to the blast furnace and everything else to the furnace, a batch is a full stack, a burned lava bucket comes back as an empty bucket, and the experience the furnace banks is paid out beside it.
  - *Courier*: keeps each site's chests stocked to its Stock rules, hauls everything else in those chests to the Storehouse, and empties companions' chests there too, leaving reserved supplies and the Never Collect list alone.
- **Logistics.** Storehouse markers make their chests and barrels shared storage. Chests within 4 blocks of a job marker, or of the work area you sized for it (a double chest counts when either half is that close), are that site's own supply, so a large field no longer needs a chest in the middle of it. Jobs fetch seeds, saplings, rods, feed, building blocks, crafting materials, and missing tools from storage, and, whenever a job ends, deposit what they gathered into the chest beside the site they worked, else a receiving Storehouse. There is no per-companion chest: the chests beside markers and inside Storehouses are the only storage.
- **Survival acquisition.** A Work Site marker is now a survival crafting recipe (a sign atop two fences, any wood) rather than creative-only. A small house or a ruined camp also generates naturally in plains/forest-family biomes, about as rare as a village, with one untamed companion beside it ready to tame the normal way; it defaults to one of your own local custom skins instead of plain Steve when you have any, falling back to Steve if not.
- **Chat, relationships & personality.** Ten personality archetypes, each with its own voice, gift preferences, and chattiness; a five-tier relationship (Stranger through Bonded) that grows on liked and loved gifts, with the companion speaking up in character the instant a tier changes - either direction - and the current tier shown on its Info tab; plain-English typed chat commands (follow, go home, stance changes) and world-state questions (nearest ore, whether it has found a given structure yet), all rule-based pattern matching rather than an LLM, with the companion remembering who it is mid-conversation with; two of the same owner's companions striking up their own banter, friendlier or more of a rivalry depending on how their personalities compare; dialogue rendered as a real floating speech bubble over the companion's head; a companion that notices you coming back after a while, waking up, and going to bed, rarely and never on a schedule (usually a head turn, sometimes a speech bubble, and after a day or more away a few words), scaled by how close you are and by a per-companion Attentiveness setting (a row, with a description of each level, in the Chat Settings dialog that only creative-mode players see); and a player-facing Config screen, reached through the vanilla Mods menu or the Chat Settings row on a companion's Behavior tab, controlling how much of it you see, down to switching companion chat off.
- **Screens that fit the window.** Every screen lays itself out from the size of the game window instead of assuming GUI scale 3 on a 1080p monitor, down to the 320x240 that Minecraft's own scale options bottom out at. On a window under about 500 GUI units wide the tab rail shrinks to icons with the names as tooltips; text that does not fit ends in an ellipsis with a tooltip instead of overlapping; the Customize tab keeps both its columns and the Work tab keeps its job names clear of their badges; the Companion List and Chat Settings keep their title and Done row fixed while the rows between them scroll; and the inventory moves just far enough to keep its Curios column and backpack panel on screen, sending a big backpack to the full backpack screen when its slots cannot fit. On a 1080p screen at GUI scale 3 the layout is as it was.
- **Shield guard.** A companion with a shield in its off hand raises it when an attacker closes in and flicks it up between flurries, dropping it to swing. A hit that lands within half a second of the shield going up is parried outright; a later one is half blocked; hits from behind are never blocked.
- **Mod compatibility.** Other mods are detected at startup and used only when present; without them nothing changes. With Hackers 'n Slashers installed, every weapon style it recognises (the vanilla mace and trident, and modded swords, greatswords, spears, katanas, scythes, and staffs) counts as a companion melee weapon, upgrades between such weapons go by attack damage, two-handed styles leave the shield in the inventory, and a shipped datapack entry stops that mod's stealth and threat systems from vetoing the companion's player targets, head glances, and target choice. With Sophisticated Backpacks installed, a backpack in a companion's chest slot is its backpack: everything it picks up and every job's cargo goes into it before the companion's own slots, deposit trips empty it, and the inventory screen gains a Backpack button that grows the window with the pack's slots (with a Full screen button for that mod's own screen). With Curios installed, a companion has Curios slots (head, necklace, back, body, bracelet, hands, ring, belt, charm, curio) that appear as a column on the left of its inventory window, items it wears take effect and appear on its model (each can be hidden), they drop when it dies, and a Sophisticated Backpack worn in the back slot works as cargo while the chest slot keeps its armor. With Hackers 'n Slashers installed, a companion holding no melee weapon punches with the plain swing and fist reach instead of the sword combo, and a sleeping companion stays asleep when that mod's stealth system notices it: that system wakes any sleeping mob of the animal and villager kind that a player has noticed, on the server and on every player's copy of it, so the companion refuses a wake nobody announced while the mod is loaded (its own wakes and damage still wake it).
- **Weapon animations.** With Hackers 'n Slashers installed and its `enable_experimental_mob_combat` turned on, companions fight with that mod's own player animations for the weapon in hand:
  - *Swings*: each of the mod's eighteen melee weapon styles, including modded weapons it recognises, plays its own combo (the sword's left and right swings, a katana's four steps, a dagger's quick stabs, a spear's thrusts, a mace's smashes, a staff's sweeps), chained back to back while the target is in reach, with the jumping slam as an opener about every ten seconds for the weapons whose style has one.
  - *Power attacks*: the style's own power attack when closing in from a distance, preceded by the weapon's charge-up pose for about 0.6 seconds; a chakram's power attack is its throw.
  - *Reach*: each style reaches as far as that weapon does, from 2.5 blocks for the sword family to 3.5 for a greatsword (a halberd or greatsword out-reaches a sword), for the melee check, the delayed hit, and the kiting strike distance.
  - *Poses*: the weapon's own ready, walking, and sprinting pose between swings; a bow gets its idle, walking, and sprinting poses and its draw, with the arms following the head's pitch and yaw.
  - *Shield and damage*: the shield flicks up between flurries, and a parry staggers the attacker so the next hit is a riposte. A companion's base attack damage is pinned to its design value of 4 every tick, so animated swings cannot compound it (that mod's delayed attack writes the total damage back as the base, which once let a saved companion reach 998 and kill a warden in one hit), and a companion saved with an inflated value is repaired on load.
- **Spellcasting.** With Iron's Spells 'n Spellbooks installed, a companion has Iron's spellbook slot, and the attack and healing spells of the book in it (or of a spell-imbued staff in hand) are cast in combat with the companion's own mana pool and cooldowns: bolts and missiles between sword swings, a heal when it is below half health. A Spellcaster entry in the Profile picker (offered only with Iron's) makes it stay back and cast, step away from anything that closes in, and fall back to melee while its mana recovers. A Cleric entry makes it the party's healer: it heals the owner, its fellow companions and itself, casts Fortify and Haste on them once a fight starts, attacks with holy spells (Guiding Bolt, Wisp, Sunbeam), and keeps back enough mana for healing. Each class casts only its own list of spells; the Behavior tab shows the list under the Profile row, green for the spells the companion carries and grey for the rest, and the Profile picker shows it on hover. Every cast plays the cast animation Iron's gives that spell on the companion's own model: a quick flick for an instant spell, a held two-armed pose for a timed one, and a short release when it lands.

Known gaps:

- Cooking and Smelting tend one station at a time and only work bills so far: no auto-cook or auto-smelt, no campfire, no banks of several furnaces, and no planning of ingredients that must be made first (rabbit stew's cooked rabbit and baked potato are bills of their own, and the bowls for any stew come from a Workshop bill or the player);
- the Kitchen's table recipes were seen working in a live game, but not recorded on the dedicated server where the missing bread was reported, which needs the same jar as the players (an older server drops a bread bill that a newer client offers);
- only Farming reads seeds from the hotbar: Wood Cutting saplings, Husbandry feed, Mining material, Crafting and Smelting inputs, and the Courier still look in cargo only, so a stack left in a hotbar slot is invisible to those jobs, and the farmer's one-minute wait before she looks at an idle field again was not timed in a live game;
- cross-dimension home return/recovery needs the home dimension's chunk to already be loaded on the server; a home in a dimension nobody has visited in a while can silently fail to resolve;
- local skin packs are per-client PNG files with no network distribution (use a Skin URL instead if every viewer needs to see the same custom appearance), and the UI ships in English only - every string goes through a translation key, so another language is one lang file away;
- the Formation grid can only place a companion whose chunk is currently loaded (an unloaded one is reported as unreachable), and a companion arriving from another dimension appears beside you and walks to its square rather than appearing in it;
- outside of kiting, and without Hackers 'n Slashers' animated swings, the ordinary melee attack still swings at vanilla's 1.4-block reach rather than the companion's own 2.8, so a one-on-one fight at full health still trades blows (with those swings on, the reach follows the weapon);
- the Low Health setting lives on the Behavior card only; unlike stance changes it has no typed chat phrases yet;
- Hackers 'n Slashers compatibility covers weapon recognition, the player's own attack animations and combos for each of the mod's eighteen melee weapon styles (each weapon gets the combo, power attack, and jumping slam its style has in the mod's presets, so a katana, a dagger, a spear, a staff, and a hammer each swing their own), the idle, walking, and sprinting pose of each style, weapon trails, and parry/riposte. It does not include the ultimate attacks (the mod has switched them off for players too), the parry, roll, dash, and bash poses, or crossbow poses. Companions still get none of that mod's crits, armor penetration, or weapon leveling, which are player-only in the mod; their reach by weapon style is this mod's own table, and their swings are sequenced by this mod rather than by the mod's own combo state machine. The charge-up poses, the per-style reach, and the bow poses are pinned by tests for timing and numbers but have not been seen in a live game yet.
- with Hackers 'n Slashers' animated swings on, each swing slows the companion's footwork and freezes its steering for most of a fight, so kiting saves a third to two thirds of the damage there instead of nearly all of it; giving it more mobility while it swings is an open decision;
- a companion in Stay has no sitting pose, since the player model has none, so it stands on its post even while the game considers it seated;
- a Sophisticated Backpacks backpack on a companion takes its chest slot unless Curios is installed, which gives it the back slot instead; the backpack's upgrades do not run for a companion, and a placed backpack is not yet a Storehouse chest;
- the Curios column has no cosmetic slots, plays no equip sound, and shows at most 48 slots, and the inline backpack panel shows only item slots, not that mod's upgrade tabs and sort buttons (the Full screen button reaches them);
- one backpack that throws disables the backpack integration for every companion until the game restarts;
- the screens fit any window down to 320x240 except the inventory, which is 360 wide and still cuts off its edges on a narrower one (vanilla's slots cannot be moved); the layouts are pinned by unit tests and were checked by screenshot at eight window sizes from 320x240 to 1280x720, but the hover tooltips (the icon-only tab names and the ones on clipped text), the scrolling Companion List and Chat Settings, and the Backpack button's fall back to the full screen have not been tried by hand in a live game yet, and no long-string language has been tried;
- Iron's spellcasting covers two fixed spell lists, fourteen attack and heal spells for the Spellcaster and nine holy ones for the Cleric; scrolls, other buffs, summons, continuous and movement spells, a mana readout, and spell icons in the spell list are not done, a spell from an addon mod is never cast, a caster that is kiting a pack casts nothing until it stops, and the casting arms do not tilt toward a target above or below the caster;
- the integration layer supports four mods so far, Hackers 'n Slashers 2.0-beta3 with Player Animation Library 1.1.6, Sophisticated Backpacks 3.26.3, Curios 9.5.1, and Iron's Spells 'n Spellbooks 3.16.3, and the GameTest run with any of them installed is read against a known set of failures caused by that mod's own join-time network payload rather than coming back fully green;
- the noticing layer (a companion reacting to its owner coming back, waking, and going to bed) is pinned by unit tests, a 300-day simulation, and GameTests but has not been seen in a live game yet: the head turn, the bubble-only lines, the Attentiveness row in Chat Settings (creative mode only), and the Config switch. It has no romance or partner lines, no variants of a line by context, and no animation beyond the head turn;
- the sleep-state fix (a companion left asleep across an unloaded night now wakes, and Summon and Home no longer leave one lying) is pinned by tests but has not been seen on a dedicated server yet, and a sleeper's travel between dimensions has no automated test;
- the 2026-11-11 dedicated-server fixes are pinned by GameTests and not yet seen on that server: a home set on top of a bed now stays in its room or tunnel, Summon works for an owner standing on a carpet, slab, or path, Home from far away waits for the home's chunk, a companion gives up her bed with growing waits instead of flickering in and out of it, and the Set Home prompt names the player's own sneak key. A Summon from far away that still fails there was not reproduced; it now logs a warning, and that line is what to report;
- the 2026-12-06 pass is pinned by unit tests and GameTests, and a companion that is following you mining safe ore near you has been seen working in a live game (it can also mine ore you placed yourself, and the Mine While Following toggle and the ore lists are the controls), but the rest has not been seen in a live game yet: a farm gets a block of water under its marker and seeds sown as the ground is tilled (one water block keeps only the 9 by 9 around it moist, so the edge of a 16 by 16 field lives on its crops); the Work Site Guide and the Bio counter fix are client screens that have not been rendered in a live game;
- the bed rework of 2026-12-06 and the sleep fixes of 2026-12-07 were seen in a development client with Hackers 'n Slashers installed (companions lay in bed all night, with one `[dropzone-sleep]` INFO line per companion on the server and on the client and no WARN) but not on a dedicated server. The flicker reported from that server matches that mod's stealth system, which wakes any sleeping mob of the animal and villager kind that a player has noticed, on the server and on every player's copy of it; while the mod is loaded a companion refuses any wake nobody announced, so any other wake asked for from the entity tick event is refused too. The server's jar and every player's jar need that build, and if a companion still flickers there, the `[dropzone-sleep]` lines in its log are what to report (a WARN ending in `StealthExtras` means an old jar). The same pass fixed five faults found by running companions through whole nights in GameTests (a Home companion whose owner was offline never going to bed, two companions shoving each other in a one-block door, companions sent Home sharing one bed, a rest before bed after Home, Summon or a dismissal, and a bed behind a wall missed by the path search), pinned by tests and not seen on a server;
- the Work Site chest reach (a chest within 4 blocks of a site's work area counts, a double chest when either half does) was seen working in a live game for a chest at the new reach and for a double chest sticking one block out of it, but a farmer or Courier using such a chest, resizing a site, a Storehouse beside a field and a chest shared by two fields are pinned by GameTests and not yet seen live. The scan looks only at loaded chunks, so a chest in an unloaded chunk is found once it loads (the scan is cached for 100 ticks); a Fishing Hole and a Storehouse still measure from their marker alone, a Workshop, Kitchen or Smelter reaches up to 7 blocks from its marker, and a mine's reach follows its whole volume. A dedicated server needs the new jar for its workers to use the wider reach;
- the play-tester pass of 2026-12-12 and the Behavior-tab work after it are pinned by unit tests and GameTests, and the Behavior tab's one-row layout, its smaller text and its boxes were seen in a live game, but the rest has not been: the layout after each box's description moved under its label, the hover hints, picking Home in Mode, the Companion List's Behavior and Work buttons, the Allies and Enemies screen (adding a player by typed name needs a second player), Attentiveness in Chat Settings, the half damage while retreating, a companion mining while her owner keeps walking and standing where she can see the ore, the Courier no longer taking an item out of the chest it is filling, and the armor panel's order (a piece already worn in the wrong slot is not moved);
- a companion made with `/summon` has no auto-skin and shows plain Steve until a skin is chosen; only a house or camp companion picks one of your local skins on its own, and each client makes that pick from its own skin folder;
- automated JUnit and NeoForge GameTests cover core state contracts; rendering, full multiplayer behavior, and broad gameplay still require the manual matrices in the development guide.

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
5. Use Behavior to set movement/combat choices, Inventory to move equipment and supplies, Home Base to set a home, and Customize to rename the companion and select a local skin or set a Skin URL.

Ordinary survival play needs none of this: craft a Work Site marker in a crafting table (a sign atop two fences, any wood), and look for a small house or a ruined camp generating naturally in plains or forest-family biomes, about as rare as a village, with an untamed companion waiting beside it to tame exactly as in step 3 above. `/locate structure dropzone:companion_house` or `/locate structure dropzone:companion_camp` finds the nearest one without exploring, if commands are available.

For an existing single-player world without commands, use **Open to LAN**, enable cheats, and start the LAN world before summoning. `/summon minecraft:pig ~ ~ ~` is a useful permission sanity check: if it fails too, the problem is command access rather than Dropzone's entity registration.

Home assignment is a two-step action: click “Set Home” in the Home Base tab, then sneak-right-click the desired block (the prompt shows whichever key you bound to sneak); the nearest standing space to the one beside the clicked face, inside the same open space, becomes the home, so clicking the top of a bed in a room or a tunnel lands in that room or tunnel and never on the roof or the hillside above it. Storage is never assigned per companion: put chests within 4 blocks of a Work Site marker or of its sized work area for that site, or inside a Storehouse marker's box for everyone.

## Local skins

Client renderer setup creates these folders inside the development game directory:

```text
run/dropzone/skins/classic/
run/dropzone/skins/slim/
```

Place PNG skins in the folder matching their player-model shape, then click Refresh. The selected skin ID is synced and persisted, but the PNG itself is not sent over the network. A client without the same file falls back to the default Steve texture - a different game directory, a moved or reinstalled instance, or a world shared with someone else are the common ways to end up without it.

## Custom skin URLs

Customize also has a Skin URL field. Paste a direct link to a 64x64 or 64x32 PNG (`http`/`https` only) and click Apply; check Slim if the image uses the narrow-arm player model. Unlike a local skin, the image itself is fetched by every client that renders the companion, so there is no file to keep in sync and no dependency on any one game directory - this is the more robust choice when the companion needs to look the same after a reload, on another PC, or for other players. Leave the field empty to use the local skin ID instead. A failed download (bad URL, unreachable host, or wrong image size) falls back to Steve and retries automatically about a minute later.

## Debugging

These commands require command permission level 2 and reset when the server restarts:

```mcfunction
/dropzone debugpath
/dropzone debugcombat
```

`debugpath` renders the active path and jump execution state only for the permission-level-2 player who enabled it. `debugcombat` enables detailed server-log output for target and combat decisions. The Home Base tab also has a client-local Show Home Radius toggle.

## License

The mod metadata currently declares **All Rights Reserved**. No separate license file is present.
