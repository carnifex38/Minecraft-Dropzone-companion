# Dropzone Companion architecture

This document is a current-state system map, not an aspirational design. Detailed behavior, tuning rationale, external API assumptions, and known defects live in `IMPLEMENTATION.md`.

## Executive summary

Dropzone Companion is a single-module Java 21 NeoForge mod for Minecraft 1.21.1. Its main domain object is one custom `TamableAnimal`, `CompanionEntity`. The server owns companion state and gameplay decisions. Vanilla Minecraft AI `Goal` and target selectors provide the behavior scheduler; the project adds small gated goals for most behaviors and a custom navigation stack for parkour jumps. Client screens send narrow custom payloads to server handlers, which verify ownership before changing the entity.

There is no database, service process, mixin, capability/attachment system, data generator output, or separate common/client source set. Persistence is Minecraft entity NBT plus vanilla equipment serialization. The mod uses NeoForge event subscribers for commands and world events, and deferred registers for the entity and menu types.

The implementation is feature-rich but concentrated: even after removing explanatory prose from source, `CompanionEntity.java` is roughly 1,100 lines and owns synced data, persistence, combat helpers, inventory, interaction, and goal registration. That makes it the most important integration point and the largest source of coupling.

## Technology snapshot

| Area | Current choice |
| --- | --- |
| Language | Java 21 |
| Game | Minecraft 1.21.1 |
| Mod loader/API | NeoForge 21.1.248; exact server and maintainer test-profile baseline |
| Mappings | Parchment 2024.11.17 for Minecraft 1.21.1 |
| Build | Gradle wrapper 9.2.1 with ModDevGradle 2.0.144 |
| Mod ID / version | `dropzone` / `0.1.0` |
| Base package | `com.dorosz.dropzone` |
| CI | One GitHub Actions job: JDK 21, `./gradlew build`, then headless NeoForge GameTests |
| Tests | JUnit 5 for pure Java logic plus registered NeoForge GameTests for entity state, authority, assignment, home, menu, and debug-payload contracts |
| Runtime assets | One English entity-name entry; UI text is otherwise constructed in Java |

## Delivery state

The repository history contains multiple milestone sequences, so an unqualified “M4” is ambiguous.

| Initiative | Implemented state |
| --- | --- |
| Original foundation/combat M0-M4 | Complete: entity scaffold, custom navigation, parkour gaps/drop shortcuts, reactive melee, inventory/equipment, ranged/adaptive combat |
| Combat hardening follow-ups | Complete in code: critical/sweep attacks, health/resource use, threat and escape sensing, swarm kiting, reachability, active defense, and last-stand behavior |
| Home Base & Companion Management M1-M5 | Complete in code: home state/UI, smart dismissal, owned-companion death recovery, idle home life, and home defense |
| Later quality-of-life work | Complete in code: release flow, rename/skins, visual armor toggles, lantern behavior, tether distance, bounded wander, and follow/chase stabilization |
| Home Base M6 - Foundation | Complete in code: entity-backed/synced/persisted Work tab settings, `CompanionJobGoal` job-priority dispatch, and Work Radius |
| Mining M6 - Scout (#31) | Complete in code: `MiningJobBehavior`/`CompanionMiningController` scan the area around the companion for exposed, allowed, fluid-safe ore and mine it into cargo |
| Mining M6 - Tunnel (#32) | Complete in code: Work Site discovery/claim/dig/release, a hardened approach/reachability/reach-height pipeline, and an in-world gridded preview |
| Mining M6 - Branch (#33) | Complete in code: fields, geometry, preview, and an interleaved dig-then-build loop that digs one floor's shaft/branches, then immediately carves and builds that same floor's own segment of an 8-step plain-block spiral staircase (cobblestone-preferred material selection, a mid-build resupply trip to the home chest) before ever touching the next floor - the staircase's own 3x3 footprint is the only place a floor is ever dug through, so there is no separate connector at all |
| Mining M6 - Quarry (#35) | Complete in code: player-controlled width/length/depth (up to 16x16 footprint), a full clear-cut of every block in the volume (not ore-selective), and an interleaved dig-then-build loop that digs one depth layer, then immediately places that layer's own single active cell of a perimeter staircase spiraling around all four inner walls - cargo overflow triggers a deposit trip to the assigned home chest before anything drops on the ground |
| Mining M6 - Spelunk (#34) | Retired - Scout's existing radius-bounded ore scan already covers the practical need; a genuinely distinct cave-traversal design would need to solve wander range, return-home, and hazard handling that Tunnel/Branch/Quarry never had to, and was judged not worth the scope |
| Mining Type field | Permanently Scout-only by design - Tunnel and Branch dispatch through claimed Work Sites, not through that field |
| Wood Cutting M6 - Scout | Complete in code: `WoodCuttingJobBehavior`/`CompanionWoodCuttingController` scan the area around the companion for an allowed, reachable log and chop it, then keep chopping straight up through every directly-connected log in that same trunk one at a time - ignoring reach/distance entirely once felling has started, per an explicit user decision - before depositing everything into cargo; leaves are deliberately left standing. Felling never looks downward from wherever the scan first found a log |
| Wood Cutting M6 - Grove Work Site | Complete in code: a renewable tree-farm Work Site (`GroveGeometry`, new) - a player-sized footprint, not a fixed-height volume like Tunnel/Branch/Quarry - that the companion clears of every currently-grown tree, felling regardless of the companion's own Wood Cutting whitelist/blacklist (mirroring how Tunnel/Branch/Quarry ignore Mining's own whitelist/blacklist), replanting a matching sapling from cargo at each trunk's base when one is available. The site is never marked permanently complete like Quarry - once nothing is currently fellable it simply releases its claim and becomes claimable again the moment something regrows; it is also never claimed in the first place unless a fellable tree is already confirmed present, specifically to avoid a claim/release flicker while waiting on regrowth. A "Free-Roam Wood Cutting" toggle (mirroring Mining's own) now exists so a companion can be restricted to Grove sites only |
| Farming M6 - Field Work Site | Complete in code: unlike Mining and Wood Cutting, Farming shipped with no free-roam scan at all - only a renewable Field Work Site (`FieldGeometry`, new, a flat footprint like Grove's rather than Tunnel/Branch/Quarry's fixed volume), reasoned to be unnecessary because farmland only exists where a player deliberately tilled it, unlike ore or wild trees. Each site is configured with exactly one crop on the marker itself (any block extending vanilla's own `CropBlock` - detected generically via its public `isMaxAge`/`getCloneItemStack` methods, so any modded crop following that same convention is automatically supported with no hardcoded species map), overriding the companion's own crop whitelist/blacklist entirely, mirroring how Grove already ignores Wood Cutting's. Within its footprint the companion tills bare dirt/grass/dirt-path into farmland (hoe required), plants the configured crop's seed from cargo on bare farmland, and harvests a mature crop of that same species before immediately replanting from the harvest's own drops or cargo - unconditionally and indefinitely, satisfying "till and plant" without ever creating farmland outside the declared footprint. A crop of a different species growing in-footprint is left untouched, matching a "this field grows what you were told to grow" model taken from MineColonies' own Field block design (one crop selected per field on the marker) |
| Fishing M6 - Fishing Hole Work Site (#20) | Complete in code: a companion casts and reels a genuine vanilla fishing rod via a per-companion `FakePlayer` (`ai/fishing/CompanionAnglerRig`) - real hook, bobber, loot table, enchantments, and rod durability, not an instant catch - at a claimed Fishing Hole requiring a genuine 3x3 patch of open water, standing at least 3 blocks back from the water's edge rather than in it. Catches deposit into cargo with no filtering; `RodSupplyController` withdraws a spare rod from the assigned chest when the equipped one breaks. A lightweight client-side payload plus a hand-drawn billboard and line render the otherwise server-only-visible hook and fishing line for onlookers |
| Fishing M6 - Opportunistic Follow/Wander (#38) | Complete in code: uniquely among every job, a second path entirely outside the Work tab's shared Home-mode scheduler - `ai/fishing/CompanionOpportunisticFishingGoal`, a standalone `Goal` - lets a companion actively Following or Wandering the player cast on its own initiative once it has a rod, finds qualifying water within its own Idle Radius, and has stood genuinely still for 15 seconds (not merely been job-eligible; a live-play-reported bug where a companion active for minutes would cast the instant water came into range at first). Catches deposit into whatever `StorageNetwork.depositTarget` resolves (a held site's chest, a receiving Storehouse, else the assigned chest) immediately as caught rather than waiting for a between-job break, since this goal never touches `CompanionJobGoal` |
| Crafting M7 - Workshop Work Site and bills (slice 1) | Complete in code: a Workshop Work Site (`WorkshopGeometry`, new - a fixed 7x7x5 box around the marker containing a real crafting table, no stored geometry) plus RimWorld-style bills on the Workshop marker itself (`worksite/CraftingBill`, saved and synced with the marker and edited on its screen, so any crafter that claims the Workshop works them; "Do X times" bills remove themselves when done, "Until you have X" bills keep the crafter's chest topped up forever). `CompanionCraftingController` plans the best satisfiable recipe for a bill from cargo plus the assigned chest (`CraftPlanner`, tag-aware, fixed-result recipes only via `CraftingRecipes`), withdraws the materials, walks to the table, performs real `assemble` crafts every 30 ticks returning container leftovers, and delivers the results back to the assigned chest; a bill with no materials is set aside for 600 ticks and the job reports no work so the scheduler moves on. The same slice made every chest trip and the table approach stand *beside* the block (`homebase/StandingSpots`) instead of on top of it. Extra input chests, the supply depot, and equipment resupply from it are the remaining slices |
| Logistics M7 - Storehouse (slice 2) | Complete in code: a Work Site marker can be a Storehouse instead of a job site (`WorkSiteKind`, `StorehouseGeometry`: a centered width x length x height box whose chests and barrels are shared storage for the placer's companions). `homebase/StorageNetwork` answers every "where do I get X / put X" question - own chest first, then storehouses nearest first - and chest trips became routed (`ChestVisit` routes, multi-stop for crafting supplies), so seeds, saplings, rods, feed, staircase materials, and crafting materials all come from any storehouse, and break deposits plus crafted output go to a receiving storehouse (per-storehouse toggle) with the own chest as fallback. Site-local chests, tool replacement from storage, and a Courier job are the remaining slices |
| Logistics M7 - Site-local chests and tool replacement (slice 3) | Complete in code: chests and barrels within 4 blocks of a Work Site marker are that site's own inputs and come first in `StorageNetwork`'s source order (site, own chest, storehouses); `WorkJobBehavior.preferredTool` lets Mining, Wood Cutting, and Farming name a pickaxe, axe, or hoe, and `CompanionJobGoal` fetches it from storage (`homebase/ToolSupply`, least-worn tool, into the hotbar) before handing the job control, with the tool gates accepting a tool that is merely fetchable. An "until you have" tool bill on a Workshop closes the loop. The Courier job is the remaining slice |
| Logistics M7 - Courier job and Stock rules (slice 4) | Complete in code: `WorkJob.COURIER` is a real Work tab job (`ai/courier/`) whose work is defined on markers: any job-site marker carries Stock rules ("keep N of item X in the chests beside this marker"), and a Courier fetches the shortfall from its own chest or a storehouse and delivers it, one claimed rule at a time (per-marker delivery claims with expiry keep two Couriers apart); with nothing to deliver it hauls output out of job-site chests (everything but the marker's own Stock rule items and the storehouses' "Never Collect" chip lists - seeds, saplings, bone meal by default) and empties owner companions' assigned chests, leaving each companion's job-reserved supplies, into a receiving storehouse, never touching storehouse chests (toggle on the Courier card). Together with slices 2 and 3 this is the full loop: workers read their site's chest first, Couriers keep it stocked from the storehouse, breaks deposit produce beside the site and Couriers carry it on to the storehouse, and Workshops keep tools and materials in stock |
| Chat/conversation | Placeholder tab only |

Other known product gaps are a missing survival acquisition/spawn flow, no standalone Guard mode, same-dimension-only home return/recovery, no network distribution for custom skin files, hard-coded English UI/messages, and automated coverage that does not exercise rendering or full multiplayer gameplay.

## Runtime context

```mermaid
flowchart LR
    Player[Player]
    Screen[Client screens]
    Renderer[Client renderer and overlays]
    Payload[NeoForge custom payloads]
    Bootstrap[Common bootstrap handlers]
    Entity[CompanionEntity]
    Goals[Goal and target selectors]
    Navigation[Custom navigation stack]
    World[Minecraft world and events]
    NBT[Entity NBT and equipment data]

    Player -->|empty-hand interact| Entity
    Entity -->|open local control screen| Screen
    Screen -->|server-bound settings/actions| Payload
    Payload --> Bootstrap
    Bootstrap -->|ownership-checked mutation| Entity
    Entity --> Goals
    Goals --> Navigation
    Goals --> World
    World -->|assignment and death events| Entity
    Entity <-->|save/load| NBT
    Entity -->|synced entity data/menu state| Screen
    Entity --> Renderer
    Navigation -->|bounded debug payload to authorized tracking players| Renderer
```

### Authority and side boundaries

- The server is authoritative for settings, inventory, targets, movement, release/dismissal, home assignment, and death recovery.
- `Dropzone.java` is common bootstrap code. It registers the entity, attributes, menu, 37 server-bound payload types, and seven client-bound payload types.
- Each mutating payload handler resolves the entity in the sending player's level and requires `companion.isOwnedBy(serverPlayer)`.
- `DropzoneClientSetup.java` is `Dist.CLIENT`-restricted and handles renderer, menu-screen, and client debug-sink registration events. `DropzoneClient.java` handles client interaction and world-render events.
- `CompanionScreen` is a plain client screen. `CompanionInventoryScreen` is backed by the server-authoritative `CompanionMenu`.
- `CompanionEntity.mobInteract()` has no client-class reference. The client interaction handler opens the control screen after the common entity returns success.

## Bootstrap and event flow

### Mod bootstrap

`Dropzone` is the `@Mod("dropzone")` entry point. During construction it:

1. Registers `ModEntityTypes.ENTITY_TYPES`.
2. Adds the companion attribute-creation listener.
3. Registers `ModMenuTypes.MENU_TYPES`.
4. Registers `worksite/ModWorkSiteBlocks`, `ModWorkSiteBlockEntities`, and `ModWorkSiteItems` - the mod's first custom `Block`/`BlockEntity`/`Item`, everything before this having been entity- or menu-based.
5. Adds common custom-payload registration.

Metadata is generated from `src/main/templates/META-INF/neoforge.mods.toml` by `generateModMetadata` and included in the main resources.

### Annotation-discovered events

- `DropzoneCommands` registers `/dropzone debugpath`, `/dropzone debugcombat`, and `/dropzone debugmining` on the server command dispatcher.
- `DebugLifecycleListener` removes path-debug and mining-debug viewers on logout, permission loss, and server shutdown.
- `WorkSiteRegistry` clears its in-memory loaded-site index on server shutdown, mirroring `DebugSettings`'s viewer-cleanup pattern.
- `BlockAssignmentListener` handles server-side sneak-right-clicks while a player has a pending home or chest assignment.
- `CompanionDeathRecoveryListener` cancels ordinary death for a tamed companion, restores health and gear, and returns it to a same-dimension home when possible. Damage that bypasses invulnerability still kills it.
- `DropzoneClientSetup` owns renderer/menu/debug-sink setup events; `DropzoneClient` owns client interaction and render-stage events.

## Package and ownership map

| Package/file | Responsibility | Important dependencies |
| --- | --- | --- |
| `Dropzone.java` | Common registration and server-bound payload handlers | entity state, pending assignments, menus |
| `DropzoneCommands.java`, `DebugSettings.java` | Process-local debug toggles and commands | navigation/combat logging and rendering |
| `entity/CompanionEntity.java` | Aggregate root: state, NBT, inventory, interaction, AI wiring, combat/equipment helpers | nearly every gameplay package |
| `entity/*Mode`, `*Stance`, `*Profile`, `HomeDuty`, `TetherDistance` | Player-facing domain values | UI, payload codecs, goal gates, NBT |
| `ai/` | Follow, bounded wander, dismissal, home wandering/sleeping, lantern reflex | `CompanionEntity`, vanilla goals |
| `ai/combat/` | Target selection, attacks, healing, retreat, threat sensing, kiting, reachability | entity combat helpers, navigation |
| `ai/pathfinding/` | Custom graph neighbors, jump execution, failure memory | vanilla ground navigation/pathfinder |
| `ai/work/` | `CompanionJobGoal` (including the pre-job tool fetch for a behavior's `preferredTool`), the job-priority scheduler/registry, between-job break control | `CompanionEntity` work-tab state, `homebase/AssignedStorage`, `homebase/ChestTripController` |
| `ai/mining/` | `MiningJobBehavior`, `CompanionMiningController` (Scout free-roam ore scan/approach/mine/deposit, Tunnel Work Site discovery/claim/dig/release, and Branch Work Site discovery/claim/dig/build/release - one floor's shaft/branches, then that same floor's own spiral-staircase segment, floor by floor, until the last floor's segment finishes - Tunnel then Branch then Scout, in that priority order), per-companion `CompanionMiningState` (`targetPos`/`buildExpectedState`/`activeSitePos`/`activeSiteTask`/`branchBuildState`)/`FailedTargetTracker`, `BranchBuildState` (a claimed multi-floor Branch site's own `floorIndex` and `DIGGING`/`BUILDING` phase for that floor, selected material, and withdraw-trip progress - never persisted, since a site's own permanent `WorkSiteMarkerBlockEntity.complete` flag, not this transient state, is what stops a finished site from ever being reclaimed and redone), `StaircaseSupplyController` (an always-available, non-break-gated trip to the home chest for staircase material, distinct from `ai/work/CompanionBreakController`'s own break-gated deposit trip, delegating its own open/hold/close chest visit to `homebase/ChestTripController`) | `ai/work` contract, `homebase/AssignedStorage`, `homebase/ChestTripController`, `worksite/` (`WorkSiteFinder`, `TunnelGeometry`, `BranchGeometry`, `StaircaseMaterials`), vanilla block-drop/tool/placement APIs |
| `ai/woodcutting/` | `WoodCuttingJobBehavior`, `TreeFeller` (walks a chosen log down to its base, flood-fills the connected same-species logs within a bounded box, and returns a bottom-up felling queue plus the grounded bases to replant), `CompanionWoodCuttingController` (free-roam scan/approach/chop/deposit, plus Grove Work Site discovery/claim/fell/replant/release - Grove before free-roam scan, mirroring Mining's Work-Site-before-Scout priority; kept independent of `ai/mining` rather than sharing its scan/approach machinery), per-companion `CompanionWoodCuttingState` (`targetPos`/`continuingTrunk`/`trunkBasePos`/`trunkSpecies`/`activeSitePos`)/`WoodCuttingFailedTargetTracker` | `ai/work` contract, `homebase/AssignedStorage`, `worksite/` (`WorkSiteFinder`, `GroveGeometry`), vanilla block-drop/tool/placement APIs |
| `ai/crafting/` | `CraftingJobBehavior`, `CompanionCraftingController` (Workshop discovery/claim, bill planning, the SUPPLY/APPROACH/CRAFT/DELIVER batch loop, blocked-bill cooldowns, release), `CompanionCraftingState`, `CraftingRecipes` (per-call fixed-result recipe index, also built client-side for the bill picker), `CraftPlanner` (recipe selection, per-craft material assignment, and the `CraftingInput` layout) | `ai/work` contract, `homebase/AssignedStorage`, `homebase/ChestTripController`, `homebase/StandingSpots`, `worksite/` (`WorkSiteFinder`, `WorkshopGeometry`, `CraftingBill`), vanilla `RecipeManager`/`CraftingInput`/`Recipe` APIs |
| `ai/courier/` | `CourierJobBehavior`, `CompanionCourierController` (scan the owner's job-site markers for Stock rules with a shortfall, claim one, PICKUP from storage, DELIVER to the site's chest; otherwise claim an owner companion's assigned chest and haul its unreserved stacks to a receiving storehouse), `CompanionCourierState` | `ai/work` contract, `homebase/StorageNetwork`, `homebase/ChestTripController`, `worksite/WorkSiteMarkerBlockEntity` (stock rules and delivery claims) |
| `ai/farming/` | `FarmingJobBehavior`, `CompanionFarmingController` (Field Work Site discovery/claim/scan/till/plant/harvest/replant/release only - no free-roam counterpart exists for this job), per-companion `CompanionFarmingState` (`targetPos`/`action` - `TILL`/`PLANT`/`HARVEST`/`activeSitePos`)/`FarmingFailedTargetTracker`, kept as its own package independent of `ai/mining` and `ai/woodcutting` for the same "don't entangle unrelated jobs" reasoning Wood Cutting was kept independent of Mining, `CargoSupplyController` (seed resupply trip, delegating its own open/hold/close chest visit to `homebase/ChestTripController`) | `ai/work` contract, `homebase/AssignedStorage`, `homebase/ChestTripController`, `worksite/` (`WorkSiteFinder`, `FieldGeometry`), vanilla `CropBlock`/block-drop/tool/placement APIs |
| `worksite/` | `WorkSiteMarkerBlock`/`BlockEntity` (a global, companion-agnostic placed marker carrying a job category, nested mining task, placer, a claim, a permanent `complete` flag cleared only when the job itself changes, Tunnel's six geometry fields, Branch's `floorCount`/`branchesPerFloor`, and Farming's `cropBlockId`), `WorkSiteRegistry` (in-memory index of currently-loaded markers), `WorkSiteFinder` (nearest-unclaimed-matching-and-not-yet-complete-site query), `TunnelGeometry` (shared origin/bounds/scan/approach-waypoint math used by both the client preview and excavation), `BranchGeometry` (shaft/branch-pair/staircase-column bounds plus its own scan/`contains`/`approachWaypoint`, all built on `TunnelGeometry`'s forward/side/origin math and reusing its `ScanResult`/`ScanOutcome` types; a `Piece`/`PieceType` pairing distinguishes mined shaft/branch pieces from the staircase for the preview; the shaft's own depth is computed from `branchesPerFloor`/`width()` rather than stored; `staircaseSegmentBounds`/`findNextUnclearedPositionForFloor`/`findNextIncompleteStaircaseCellForFloor` scope digging and building to one floor at a time - the staircase's own 3x3 footprint is the only place a floor is ever dug through, so there is no separate connector concept anywhere in this file), `StaircaseMaterials` (build-material selection only - cobblestone preferred, else the most-plentiful other placeable solid block; every tread is always a plain block, never a vanilla stairs variant), `GroveGeometry` (Wood Cutting's own footprint - a `groveWidth()`x`groveLength()` area centered on the same forward/side/origin projection, exposing `footprintColumns` and a `isTreeBase` per-column query rather than a fixed dig volume, since a grove's height is never player-set; reuses `TunnelGeometry.Bounds` for its own flat preview plate rather than defining a new bounds type), `FieldGeometry` (Farming's own footprint - a `fieldWidth()`x`fieldLength()` flat area like `GroveGeometry`'s, but centered on the marker's own position rather than projecting away from it the way every other task's footprint/volume does, since a field surrounds the scarecrow-like marker it belongs to rather than sitting to one side of it; `offsetForward`/`offsetSide`/`offsetVertical` are meaningless for this task and the marker's own column sits at the dead center of the footprint, unusable since it's occupied by the marker block itself), `WorkshopGeometry` (Crafting's Workshop - a fixed 7x7x5 box centered on the marker with no stored geometry fields, inside which the nearest crafting table is the workbench), `CraftingBill` (the Workshop's bill record and its string codec - the marker stores the list, since a bill describes work at a place rather than a companion's setting; the same record, mode fixed to until-have, is every job site's Stock rule list for the Courier, alongside the marker's transient per-item delivery claims), `StorehouseGeometry` (the Storehouse kind's centered width x length x height box and its chest/barrel discovery, double chests listed once), `SiteStorageGeometry` (the fixed 9x9x4 box around any job marker whose chests are that site's own inputs), `WorkSiteKind` (WORK or STOREHOUSE - a storehouse keeps its old category but is skipped by every job-site lookup), `WorkSiteIntField` (the enum multiplexing all nineteen geometry and storehouse setters, across every category, onto one payload) | vanilla block/block-entity registration, `entity/WorkJob`, `entity/WorkSiteJobType` |
| `homebase/` | Two-step block assignment, home-position resolution, death recovery, assigned-storage deposit, `CargoSupplyController` (the shared withdraw-one-item-into-cargo trip behind Farming's seed resupply and Grove's sapling fetch), `StorageNetwork` (the stateless source/deposit resolver: the claimed site's own chests first, then the own chest, then the placer's storehouses nearest first; withdraw routes, multi-stop supply planning, deposit targets - the chest beside the site being or just worked first, then a receiving storehouse, then the own chest), `ToolSupply` (fetchable-tool gate and the fetch trip that equips the least-worn tool from any source), `StandingSpots` (the shared beside-the-block standing-spot search every chest trip and the crafting table approach use, so a companion never works from on top of a chest or station), `ChestVisit`/`ChestTripController` (the shared routed open/hold/close chest-visit lifecycle and withdraw-retry cooldown every job's own chest trip - the between-job break deposit, Mining's staircase-material trip, Farming's seed trip - now delegates to, replacing three independently drifting copies; every interruption path calls `ChestTripController.abandon` so a lid can never be left open by a mode switch, a chest reassignment, or a companion release mid-visit), `ContainerAnimation` (drives a real chest/barrel open-close animation and sound for every companion chest visit, bypassing vanilla's player-only opener tracking, which a non-player companion can never satisfy; reference-counted per dimension/position so two companions sharing a chest can't close the lid on each other) | NeoForge world events, entity home state |
| `inventory/` | Menu type, equipment-container adapters, slot rules, shift-click routing | entity equipment and 36-slot storage |
| `network/` | 44 payload records and codecs | common/client registration sites |
| `client/gui/` | Tabbed control screen, two-panel inventory screen, the placer-only Work Site config screen (whose Crafting page carries the Workshop's scrollable bill list), and the `ItemCandidateGrid` searchable icon grid and `ItemSlotCell` chip both screens' item pickers and chip lists share | synced entity/block-entity state and server payloads |
| `client/render/`, `client/skin/` | Player-model renderer and local PNG skin library | entity appearance data |
| `client/DropzoneClient*`, `client/debug/` | Client setup, interaction and render events, path and radius (home/work) overlays, and the Work Site Tunnel/Branch preview overlay | debug payload/cache and synced home data |

## Companion domain model

### Lifecycle

1. The entity currently enters play through a command such as `/summon dropzone:companion`; no item or natural spawning is registered.
2. Empty-hand interaction with an untamed companion calls `tame(player)` and switches it to Follow.
3. Empty-hand interaction by the owner opens `CompanionScreen`. Holding an item delegates to vanilla interaction instead.
4. The player configures behavior, combat, inventory, home, and appearance from the UI.
5. “Return to Home” arms `CompanionDismissalGoal`; it waits for conflicting combat/healing to end, walks away from the owner when possible, teleports to a same-dimension home, and changes the real mode to Home.
6. Ordinary lethal damage to a tamed companion is canceled by `CompanionDeathRecoveryListener`; gear remains intact and the companion recovers, returning to a stored same-dimension home when one exists.
7. Release removes ownership and private home data. The untamed entity remains persistent, can be claimed by another player, and dies/drops equipment and stored inventory normally.

### Player-facing state

| Concept | Values/default | Used by |
| --- | --- | --- |
| Mode | Follow, Stay, Wander, Home; fresh synced default is Wander, claiming switches to Follow | movement and home-life goals |
| Combat stance | Passive, Defensive, Reactive (default), Aggressive | target-selector eligibility |
| Combat profile | Melee (default), Ranged, Adaptive, Melee-First | weapon selection and attack goal eligibility |
| Tether distance | 12 (default), 32, or 64 blocks | vanilla follow teleport threshold override |
| Wander radius | 8-64, default 24 | vanilla movement restriction while wandering |
| Home | position, dimension, storage position, radius 8-64/default 16 | dismissal, recovery, home life, home defense; storage's first and only consumer is the between-job break routine below |
| Work radius | 16-128, default 48 | movement restriction while `CompanionJobGoal` has an active job; independent of Home Radius so a job can range farther than the idle-life safe zone |
| Breaks | enabled toggle (default on), duration 30s-3min in 30s steps | between-job routine: deposit cargo at the assigned chest if one resolves, then idle for the remaining duration; disabled means a finished job is immediately followed by the next one |
| Home duties | Defend Home, Crop Farming, Animal Gathering | only Defend Home has runtime behavior |
| Appearance | name, opaque skin ID, four armor-hide flags | renderer and UI |
| Lantern | enabled toggle | flagless light-level reflex and off-hand equipment swap |

Home is intentionally not a selectable button. It represents the real “stationed at base” state reached by dismissal or recovery. Stay uses vanilla sitting and blocks movement; Home leaves the companion free to wander, sleep, and defend itself.

### State storage

State visible to the client is generally stored as `SynchedEntityData` and also written to NBT. This includes mode, stance, profile, tether, skin ID, lantern preference, armor visibility, home positions/radius, work radius, wander radius, breaks-enabled and break duration, and duty toggles. Custom name and vanilla equipment use inherited Minecraft persistence.

The 36-slot `SimpleContainer` is written beneath `CompanionInventory`. Indices `0..8` are the AI-visible hotbar; indices `9..35` are general cargo. The menu deliberately draws the cargo grid before the hotbar but maps them back to those semantic ranges.

Server-only or transient state is kept out of synced data when the client does not need it:

- `homeDimension` is server-only but NBT-persisted.
- `wanderAnchor` is server-only and re-captured when Wander is selected or restored.
- dismissal requests, well-fed regeneration timers, healing phases, goal-local timers, jump failure memory, whether `CompanionJobGoal` currently has an active job, the Work Site the companion's last job held (kept only for the break deposit that follows it), and the current break's end tick are session/transient state (the break end tick is synced for the UI countdown but not NBT-persisted).
- pending block assignments are held in a static per-player map keyed by player UUID, store the companion UUID and starting dimension, expire after two minutes, and are not persisted.
- path-debug viewers are a transient per-player UUID set; combat debug is a transient server-process-wide flag. Both reset on restart.

When adding persistent state, define a safe default, decide whether the client needs synchronization, save it, load it defensively for older/malformed saves, and preserve behavior for saves where the key is absent.

## AI scheduling

The project uses vanilla `GoalSelector`; lower numbers have higher priority. Flags such as `MOVE` and `LOOK` determine conflicts. An already-running goal is preempted only by a strictly higher-priority compatible goal. Several priority choices are therefore correctness constraints, not presentation order.

### Action goals

| Priority | Goals | Role |
| --- | --- | --- |
| 0 | `FloatGoal` | Water survival |
| 1 | `SitWhenOrderedToGoal` | Stay-mode immobilization |
| 2 | Emergency Retreat; Weapon Selection; Target Reachability; Active Defense; Lantern; Open Door; Fence Gate | Critical retreat plus mostly flagless pre-combat/reflex work |
| 3 | Kiting | Swarm response; must lose to retreat and beat normal attacks |
| 4 | Melee Attack; Ranged Attack; Health Eating; Dismissal | Mutually gated active work; dismissal waits rather than interrupting an active peer |
| 5 | Follow | Follow-mode locomotion |
| 6 | Equipment Upgrade | Flagless equipment improvement |
| 7 | Wander | Bounded Wander-mode locomotion |
| 8 | Bed Sleep | Home-mode idle life; preempts idle home wandering |
| 9 | `CompanionJobGoal` | Home-mode-only work-job dispatch; ranks enabled jobs by priority tier (1-4), then least-recently-served, then the fixed job order, delegates to the first registered `WorkJobBehavior` with work, re-arbitrates at controller-raised checkpoints (yielding to a strictly higher tier, or ending an exhausted work stretch into a break or a same-tier rotation), switches the movement restriction to Work Radius while it holds control, and drives the break/deposit routine. Mining, Wood Cutting, Farming, Fishing, and Husbandry are registered; Cooking and Crafting remain unregistered and therefore inert |
| 10 | Home Wander | Lowest-priority Home-mode movement - must sit numerically below `CompanionJobGoal` so an available job can actually interrupt aimless wandering; `WrappedGoal.canBeReplacedBy` only lets a *lower*-numbered goal preempt a running one, so the reverse ordering (fixed 2026-09-04) let Home Wander hold the movement flags indefinitely once started, since its own `!isWorkJobRunning()` guard can never see a job that was never allowed to start |

### Target goals

| Priority | Goal | Eligibility |
| --- | --- | --- |
| 1 | Defend Owner | Defensive and above |
| 2 | Assist Owner | Reactive and above |
| 3 | Self Defense | Defensive and above |
| 4 | Defend Home | Home mode plus enabled duty and home radius |
| 5 | Hunt Hostiles | Aggressive stance |

Target selection decides whether and whom to fight; melee/ranged action goals decide how to fight. Combat profile is separate from stance. Selecting Passive clears the active target, stops combat navigation, and continuation checks reject further combat. Same-owner ally checks compare stored owner UUIDs, so they remain valid while the owner is offline.

Changing flags, priorities, `canUse()`, or `canContinueToUse()` requires reviewing the full tables, not just the edited class.

## Pathfinding

`CompanionPathNavigation` replaces `GroundPathNavigation`'s `WalkNodeEvaluator` with `CompanionNodeEvaluator` and raises the visited-node multiplier to account for extra branching.

Both `setCanPassDoors` and `setCanOpenDoors` are enabled on the node evaluator, so a closed wooden door already resolves to a normal walkable graph node; vanilla `OpenDoorGoal` (registered flagless at priority 2, alongside the other reflex goals) is what actually swings it open as the companion approaches and closes it again once it has passed through. Iron doors are never opened, matching both the node evaluator's and `OpenDoorGoal`'s own shared exclusion.

Fence gates get the same walkable-door treatment through a different path, because nothing in vanilla wires one up for them: the `DOOR_WOOD_CLOSED`-to-`WALKABLE_DOOR` conversion above is hardcoded to `instanceof DoorBlock`, and stock Minecraft ships no AI goal that opens a fence gate at all - mobs simply cannot, unlike a door, a well-known vanilla gap. `CompanionNodeEvaluator` overrides `getPathType` to reclassify a closed `FenceGateBlock` as `PathType.DOOR_WOOD_CLOSED` before returning it, so the existing `canPassDoors`/`canOpenDoors`-gated conversion promotes it to `WALKABLE_DOOR` automatically - no new node type, no separate graph logic. `CompanionFenceGateGoal` (registered flagless at priority 2, next to `OpenDoorGoal`) does the physical opening/closing; it's written from scratch rather than subclassing vanilla's `DoorInteractGoal`/`OpenDoorGoal`, since both hard-cast to `DoorBlock` internally and can't be retargeted. The reclassification alone wasn't enough: `appendGapJumpNeighbors`'s `hasGap` check used the static, non-overridable `getPathTypeStatic` and treated anything but plain `WALKABLE` as a jumpable gap, so a closed gate - with open air above it, unlike a door's own genuine two-tall collision - looked like clear terrain to hop over, offering a shortcut candidate that skipped the gate's own graph node entirely and left the reclassification never exercised on the chosen path. Real closed doors already carried this same latent flaw; it just never surfaced because a door's upper-half collision independently blocks the jump arc. `hasGap` now calls the instance `getPathType` (so it sees the reclassification) and excludes `DOOR_WOOD_CLOSED`/`DOOR_IRON_CLOSED` from counting as a gap at all. A separate live-play report ("the companion thinks it can jump over a fence sometimes") found the other half of gap-jump acceptance had its own bug: `isArcRoughlyClear`'s per-block collision check queried the exact probed cell, missing a plain fence's own collision shape (`CrossCollisionBlock`'s `collisionHeight`, 1.5 blocks tall) spilling into the cell above it - the same real mechanic that stops a player walking over a fence. It now runs a real `AABB`/`level.noCollision` region check instead, matching `canReachWithoutCollision`'s existing approach elsewhere in this class.

`CompanionNodeEvaluator` separately appends up-to-one-block climb neighbors directly above and below the current node whenever that adjacent position is itself `BlockTags.CLIMBABLE` (a ladder or any vine variant) and the companion's full height fits within the climbable column. Unlike a gap jump, a climb edge is an ordinary adjacent (not multi-block) A* edge, so it needs no traversal-cost multiplier and no `SAFE_FALL_HEIGHT`-style cap - vanilla `LivingEntity` movement already grants automatic climb velocity to any entity walking into a climbable it collides with, so plain node-to-node walking carries the companion up or down once the path routes through the column. The base of a ladder is already ordinarily walkable (solid ground beneath it) and exiting the top is an ordinary sideways step onto solid ground next to the column (vanilla's own existing logic, unchanged), so this pass only had to fill the middle: continuing straight through consecutive climbable tiles that vanilla's own evaluator would otherwise treat as an ungrounded, unwalkable gap. Both ends deliberately require a genuine climbable or genuine solid ground, never plain open air, on both the ascend and descend sides - a live-play-tested attempt at relaxing the ascend side to also accept a collision-empty landing directly above the last rung reached the field before being caught: without solid footing actually there, the companion had nothing to stand on and dropped straight back into the shaft. Failed climb attempts share the same `JumpFailureTracker` instance jumps use.

`CompanionPathFinder` reconstructs every path as a `CompanionPath`, not a plain vanilla `Path`, specifically so movement execution stays steerable while climbing. Vanilla's own `Path.getEntityPosAtNode` targets a node's dead center; for a climb node that sits directly above or below the previous one, that center is nearly exactly where the companion already stands, so the horizontal steering delta `MoveControl` computes its facing from collapses toward zero - and `atan2` near zero is highly sensitive to tiny position noise, so the companion's facing could spin tick to tick instead of holding steady into the wall, sliding off the column and needing to reapproach. `CompanionPath` overrides that one method to bias the steering target toward the climbable's own mounted wall (`LadderBlock.FACING`'s opposite, or whichever side a `VineBlock` is actually attached to), giving `MoveControl` a stable, non-degenerate direction to steer toward instead - but only once the companion is already climbing (the target node's predecessor sits at the same x/z, one block away in y): biasing the very first, horizontally-approached node too pulled the companion's approach off its intended line and into a corner it was never meant to cut, a real regression caught by manual testing on the very next retry. Entry onto a ladder's base, every ordinary walking node, and everything else falls through to vanilla's own center-of-block calculation unchanged.

Even with a stable steering target, live testing kept sliding the companion off a ladder mid-climb. `CompanionEntity` now installs a `CompanionMoveControl` in place of vanilla's own default (assigned once, directly, in its constructor - `Mob` exposes no override hook for this, only the plain protected field): vanilla `MoveControl.tick()` decides whether to trigger an actual jump purely from whether the wanted position is higher than `maxUpStep()`, with no awareness that a target directly overhead might mean climbing rather than needing to hop a ledge - and a climbed block is always taller than that step height, so vanilla was calling a real, ballistic jump on *every single tick* of every climb. That jump carries whatever residual horizontal momentum the companion has, onto a column only one block wide, which is what was actually throwing it off to the side rather than the steering direction alone. `CompanionMoveControl` only overrides the behavior while `this.mob.onClimbable()` is true: it skips the jump decision entirely for that tick and just re-aims yaw at the (already wall-biased) target every tick, leaving vanilla's own passive climb-assist - automatic upward velocity granted to any entity colliding with a climbable while trying to move into it - as the only thing doing the ascending. Every other movement case (approaching a ladder, walking normally, everything not on a climbable) falls straight through to vanilla `MoveControl.tick()` unchanged.

One more live-play defect in the same family, this time in the graph rather than execution: `appendGapJumpNeighbors` had no concept that a climbable is a poor jump takeoff - it evaluated jump candidates from every node, including ladder rungs, and `PathExecutionController`'s launch math assumes ordinary ground footing, so a jump A* happened to select mid-climb could fail oddly and drop the companion back down the column. `CompanionNodeEvaluator.getNeighbors` now skips the whole gap-jump pass whenever the current node is itself climbable, proposing only climb continuations from there; every other node is unaffected.

The pipeline is:

1. Vanilla walking neighbors are generated unchanged.
2. `CompanionNodeEvaluator` appends straight/diagonal landing candidates two or three blocks away when an intermediate gap exists. It allows same-height landings and descending shortcuts within `SAFE_FALL_HEIGHT`, checks path type/headroom, and ignores recently failed edges.
3. A* returns an ordinary Minecraft `Path` containing some non-adjacent node pairs.
4. `PathExecutionController` detects those edges during navigation ticks, validates live landing support, centers the takeoff, triggers a normal mob jump, and adds the minimum horizontal velocity needed for the distance/drop.
5. Landing position and maximum airborne time determine success. Failure is recorded for 15 seconds and navigation is stopped so the owning goal recomputes a route without that edge.

Entity-target paths use the target's last grounded block while the target is airborne, reducing transient follow/chase paths into gaps. Movement restrictions use vanilla `Mob.restrictTo`: Home uses the home position/radius and Wander uses its captured anchor/radius. The restriction is a 3D sphere even though the debug overlay draws a horizontal circle.

Path debugging is registered through the common payload boundary and produced only on the logical server. `/dropzone debugpath` maintains a per-player session toggle, requires permission level 2, and updates only enabled, still-authorized players who track the companion within its entity tracking range. Snapshots are limited to 128 nodes and one send per five ticks per companion. A separate clear payload handles disabling and completed paths. Client caches also clear on entity unload, login/logout, player recreation, and dimension change, with a five-second timeout as a final safety net. A common no-op sink keeps dedicated-server class loading free of client classes. Debugging never mutates entity names. Jump nodes use the evaluator's coordinate cache, while `CompanionPathFinder` applies the jump-specific traversal cost separately from geometric range so ordinary walking into the same coordinate retains its normal cost.

## Combat and survival

Combat is split into focused goals and shared helpers:

- Stance-gated target goals acquire owner attackers, owner targets, self attackers, home intruders, or nearby hostiles.
- `CompanionWeaponSelectionGoal` and entity helpers choose/swap hotbar weapons before attack goals evaluate.
- Melee supports critical-fall and sweep behavior; ranged delegates much of its cadence/kiting to vanilla bow AI.
- `CompanionTargetReachabilityGoal` replaces persistently unreachable targets.
- `CompanionThreatSensor` centralizes nearby-hostile, ranged-threat, and escape-route queries.
- Emergency retreat, swarm kiting, and active defense layer higher-priority responses over ordinary attacks.
- `CompanionHealingConsumption` runs real item-use phases for food and potions. Food grants a transient 30-second slow-regeneration window rather than introducing hunger.
- Main-hand changes synchronize shield suitability, including manual menu changes and a post-load self-heal for older mismatched saves.

Combat tuning constants remain in the owning class; their cross-class meaning and rationale live in `IMPLEMENTATION.md`. Prefer changing the owning goal/helper rather than adding more branches to `CompanionEntity` unless the behavior genuinely spans equipment, persistence, or multiple goals.

## UI, inventory, and networking

### Tabbed control screen

`CompanionScreen` opens locally after an owned empty-hand interaction. It is a left icon nav rail plus one settings card on the right, all built from small `AbstractWidget` subclasses local to the screen (`NavRailButton`, `FieldRow`, `DropdownOptionRow`, `ToggleRow`, `StepSlider`, `RadiusSlider`, `ItemSlotCell`, `ItemCandidateGrid`, `WorkJobRow`, `BreakStatusLabel`, `SectionLabel`, `EntityPreviewPanel`) — no textures, panels are `GuiGraphics.fill` borders/backgrounds, consistent with the rest of the client package. Chat is not in the nav rail; there is no dialogue model or server protocol for it yet. Nav-rail and Work-job icons are real vanilla `Item` icons via `GuiGraphics.renderItem`, not drawn shapes.

The whole nav-rail/work-list/card cluster is capped at `MAX_PANEL_HEIGHT` (360, matching `CARD_MAX_WIDTH`'s existing 360 cap on the horizontal axis) and vertically centered in the window, the same way the cluster is already horizontally centered; `cardTop()`/`cardBottom()` are the single source of truth for its vertical bounds, so every tab's layout follows without individually knowing about the cap. Before this the cluster always spanned from just under the title to just above the window's bottom edge regardless of content, which read as oversized on tall windows.

The Work tab's job-priority list now scrolls independently of the settings card, mirroring the card's own existing scroll mechanism rather than inventing a second one: `workListWidgets`/`workListScrollOffset`/`workListContentHeight`/`workListMaxScroll` parallel `cardWidgets`/`cardScrollOffset`/`cardContentHeight`/`cardMaxScroll` exactly, `addWorkListWidget` parallels `addCardWidget` (both call the vanilla `addWidget` for input routing but render manually so a scroll offset can be applied), and `renderWorkListWidgets` parallels `renderCardWidgets` (scissor the column, draw its own scrollbar). `workListRowsTop()` is the one place the current scroll offset is subtracted, so every row position (and the tier-badge tooltip hit test) stays correct while scrolled without its own adjustment. This exists as a safety net for lower resolutions or a future longer job list; at the current fixed seven jobs it is not expected to need scrolling on a typically sized window.

Every `FieldRow` (Mode, Stance, Profile, and each Work category's own field) opens a full-option dropdown list in place of the card content rather than cycling on click; picking an option or Cancel returns to the normal card. The Behavior/Home Base/Work cards scroll (mouse wheel, with a scrollbar) independently of the nav rail and Work job list, since their content can exceed the visible height.

- Behavior: mode/stance/profile as dropdown field rows, wander radius, tether distance, lantern toggle, release, and the entry to Inventory.
- Inventory: sends an open-menu request; the server opens `CompanionMenu` and the client transitions to `CompanionInventoryScreen`, which now has its own "< Back" button to return to `CompanionScreen`.
- Home Base: home/storage assignment, home radius, work radius, a client-only overlay toggle for each radius (distinct colors, both centered on home, either or both can be shown at once), duty toggles (Defend Home only — Crop Farming and Animal Gathering moved to the Work tab's Farming/Husbandry categories), and Return to Home.
- Work: real, entity-backed settings as of Milestone 6 Foundation — an independently scrolling job list in a fixed order (Mining, Fishing, Farming, Husbandry, Wood Cutting, Cooking, Crafting, Courier), Enable All/Disable All buttons, a break status line, a Take Breaks toggle, a Break Duration slider (30s-3min in 30s steps), a Job Timer slider (5/10/15/30min, one shared value for every job rather than per-category; since the tiered scheduler it is the work stretch a companion completes before a break or a same-tier rotation), a numbered priority-tier badge on every row (1 runs first, 4 last; left click more urgent, right click less, wrapping; equal tiers take turns, longest-waiting first), and a per-category settings card. Item-based categories (Mining/Farming/Wood Cutting/Cooking) use a slot-grid + "+" picker backed by the real item registry filtered through `ItemCategory` (NeoForge `c:ores`/`c:crops`/`c:foods` tags or vanilla `#minecraft:logs`), so modded items appear automatically; Crafting's card carries no settings at all - its bills live on the Workshop marker's own screen, edited there with the same searchable icon grid (`ItemCandidateGrid`, shared by both screens) - see `IMPLEMENTATION.md`'s "Crafting M7" section; Fishing has no item filter (catches are random) but does carry a static informational row, "Water Needed: 3x3 open water, minimum" - `WorkCategoryDef` gained an optional `hint` string (`null` for every category but Fishing) rendered generically in `buildWorkCard()` rather than a Fishing-specific branch, so any future job needing the same kind of player-facing caveat can reuse it; Husbandry uses task toggles (Collect Milk/Shear Wool/Collect Eggs/Breed Animals/Auto-Slaughter Surplus) plus a slaughter-threshold slider instead of an item list; Mining's only field option is "Scout" and always will be (Tunnel/Branch/Quarry shipped through claimed Work Sites instead of this field; Spelunk was retired rather than built) and its one slider is Search Radius, which bounds how far `MiningJobBehavior` scans from the companion for a target (`WorkCategoryState`'s constructor clamps a stale persisted field index into the current option count so shrinking a dropdown's option list, as Mining's did, can never throw). Every control reads from and writes through `CompanionEntity` (`WorkJob`-keyed enabled flags, job order, per-job `WorkJobSettings`, whitelist/blacklist item sets, breaks-enabled flag, break duration, Job Timer) and sends one of the `SetWorkJob*`/`SetAllWorkJobsEnabled`/`SetBreaksEnabled`/`SetBreakDuration`/`SetJobTimer` payloads on change, so state now persists across screen close/reopen and world save/reload. `CompanionScreen`'s only screen-local Work-tab state is `selectedWorkJob` and the job list's own scroll offset — neither is a server-authoritative "running" flag. The break status line reads the entity's synced break-end tick directly every frame rather than being rebuilt on a timer, so its countdown stays live while the screen sits open. `WorkJob.MINING`, `WOOD_CUTTING`, `FARMING`, `FISHING`, and `HUSBANDRY` have real registered behavior - Fishing uniquely also runs a second, standalone opportunistic path outside this scheduler entirely while Following or Wandering, gated by this same Auto/Manual field (see `IMPLEMENTATION.md`'s "Fishing M6" section); `CRAFTING` has real registered behavior as of the Workshop slice (a claimed Workshop Work Site with a crafting table, driven by the companion's bills); only `COOKING` remains unregistered and therefore inert. See "AI scheduling" and `IMPLEMENTATION.md`'s "Why job dispatch is one shared Goal" for how each job registers into the same scheduler.
- Customize: local skin scan/search/preview plus rename, unchanged in behavior, laid out inside a fixed-width card frame (preview, name field, and outer panel all share one column width so the preview centers correctly instead of overflowing it).

The screen updates its client replica optimistically before sending settings payloads, so rebuilt controls reflect the click immediately. The server remains authoritative and independently validates the request.

`CompanionScreen.render()` must call `super.render()` before drawing any of its own card/panel content: vanilla `Screen.render()` triggers the world-blur post-process as its first action, and anything already drawn to the framebuffer at that point gets blurred along with the world. Content drawn after `super.render()` returns is unaffected.

### Inventory

`CompanionMenu` is a two-panel 352+ pixel layout using vanilla slot/container mechanics:

- Companion: main hand, off hand, four armor slots, 27 cargo slots, and 9 hotbar slots.
- Player: four armor slots, off hand, 27 inventory slots, and 9 hotbar slots.

`stillValid()` requires the companion to be alive, owned by the player, and within the player's entity-interaction reach plus Minecraft's four-block menu allowance. The open payload applies the same predicate before menu creation. Equipment adapters route changes through `LivingEntity.setItemSlot()`, preserving attributes and the entity's main-hand synchronization hook. Shift-click routing is deliberately asymmetric and encoded through fixed menu index ranges; changing slot construction order requires changing every matching range.

### Payloads

The `network` package has 44 records: 37 server-bound control/action payloads plus seven client-bound payloads (path-debug and mining-debug snapshot/clear, the fishing hook snapshot/clear, and the Work Site companion-candidates reply). Payloads use registrar protocol version `"1"`. Records only encode values; authority checks and effects live in `Dropzone`, navigation, or the client bootstrap. `DebugPacketDistribution` (not a payload itself) holds the one tracking-range/permission/opt-in check both debug channels send through, factored out of `CompanionPathNavigation` when the mining debug channel needed the identical logic - it lives in `network/` rather than in `DebugSettings` because it depends on Minecraft/NeoForge types that `DebugSettings` deliberately avoids so its viewer-set logic stays plain-JUnit-testable.

The current pattern for a new owner-only setting is:

1. Add or reuse a domain value and entity getter/setter.
2. Add synced data and NBT when the setting must persist and/or render client-side.
3. Add a small payload record with codec and type.
4. Register it in common `Dropzone.registerPayloads()`.
5. Resolve the companion from the sender's level and check ownership before applying it.
6. Send it from the UI without duplicating server rules on the client.

Numeric/string limits must be enforced again on the entity/server, even when the UI already clamps them.

## Rendering and customization

`CompanionRenderer` uses a vanilla `PlayerModel` and the default wide Steve texture unless `SkinLibrary` resolves a selected local preset. Armor layers are wrapped so each visual piece can be hidden without removing equipment or attributes. Item rendering is adjusted for sleep state.

`SkinLibrary` scans `<game directory>/dropzone/skins/classic` and `slim` during client renderer setup, creates the directories if absent, sanitizes filenames into resource IDs, and registers dynamic textures before a world can render companions. The model shape comes from the folder. Only the opaque skin ID is synced; PNG contents remain local, so multiplayer clients need matching files or see Steve. Refresh reloads active textures, releases deleted registrations, and resolves sanitized-ID collisions deterministically as detailed in `IMPLEMENTATION.md`.

## Build and validation

The supported baseline is a full JDK 21. Gradle itself must start on a modern JDK, and NeoForm artifact creation needs the Java compiler; a Java 21 JRE can start Gradle but fails later because `javax.tools.JavaCompiler` is unavailable.

The compatibility target is Minecraft 1.21.1 plus NeoForge 21.1.248, matching both `gradle.properties` and the deployment server/maintainer CurseForge profile. The generated dependency range is currently `[21.1.248,)`; treat later NeoForge builds as unverified until tested rather than assuming that range is a compatibility guarantee.

Primary commands:

```text
gradlew build
gradlew test
gradlew runClient
gradlew runServer
scripts/run-gametests.sh
gradlew runData
```

CI runs `build`, including JUnit discovery, and then the headless GameTest wrapper. Both layers reject zero discovered tests. Behavior work outside their assertions still needs a focused `runClient` smoke test, and side-boundary changes need a dedicated-server check.

Useful manual checks include:

- summon, claim, reopen, save/reload;
- every changed mode/stance/profile transition;
- inventory drag and shift-click in both directions, including hotbar semantics;
- same-dimension and missing/cross-dimension home behavior;
- ordinary death recovery versus release and real death;
- single hostile, ranged hostile, unreachable hostile, and three-hostile swarm combat;
- path-debug jump success/failure and replanning;
- client fallback when a selected skin file is missing.

## Risks and extension seams

### Current risks

- `CompanionEntity` is a large aggregate with many reasons to change. Extract only when a coherent behavior has a second consumer or a stable interface; partial duplication is worse than its current concentration.
- Automated coverage protects representative save compatibility, owner gating, pending assignments, safe-home resolution, menu indices, jump-failure expiry, and debug scope/payload bounds. Goal scheduling, rendering, full network transport, and multiplayer gameplay remain manual risks.
- Much UI text is hard-coded rather than translated through language keys.
- The assigned base-storage position has exactly one consumer today: the between-job break routine. No job itself deposits mid-task; a full cargo hold still just sits full until the current job ends and a break starts.
- Dismissal and death recovery deliberately skip cross-dimension teleportation.
- Skin selections are IDs without asset distribution.
- Hand-maintained source and configuration intentionally contain no explanatory comments. Architectural rationale belongs in `IMPLEMENTATION.md` and validation requirements belong in `DEVELOPMENT.md`; generated Gradle wrappers and documentation are exempt.
- Climb-neighbor generation is deliberately one node per block, not a jump-style multi-block edge, so it needed no changes to `CompanionPathFinder` or `PathExecutionController` - see "Pathfinding". A companion can only enter a climbable column from its base (already ordinarily walkable) or while already standing in one; approaching a descending shaft from the side at its very top, with nothing but the shaft's own top rung to step onto, is not yet a proposed edge. Not yet observed as a real limitation in practice, but worth knowing before assuming every ladder orientation is covered.

### Intended extension seams

- New behavior modes: add the enum value, synced/NBT compatibility, UI control if player-selectable, and separately gated goals.
- New home duties: use `HomeDuty` plus entity storage/UI/payload, then implement an explicit Home-mode goal. Crop Farming and Animal Gathering already have the storage half only.
- Base storage: reuse `getHomeChestPos()` and validate the live block entity/container before any duty transfers items; the stored coordinate alone is not proof the container still exists.
- Chat: add a nav rail entry and card to `CompanionScreen`; no dialogue model or server protocol exists yet.
- Work (Milestone 6): Foundation is done — `CompanionJobGoal` (priority 9), `ai/work/WorkJobBehaviorRegistry`, and `ai/work/WorkJobScheduler` are wired and entity-backed. A new job implements `WorkJobBehavior` (`isActive`/`onGainControl`/`tick`/`onLoseControl`, the last receiving a `ControlLossReason` of `INTERRUPTED`, `RELEASED`, or `YIELDED` - on `YIELDED` it must release its Work Site claim so another companion can take the work), calls `companion.markWorkCheckpoint()` after every completed unit of work so the scheduler can re-arbitrate tiers and end work stretches, and registers itself into `WorkJobBehaviorRegistry` (see `Dropzone`'s constructor for the one bootstrap call site); it never touches `registerGoals()` or vanilla priorities. See `IMPLEMENTATION.md`'s "Why job dispatch is one shared Goal" and "Priority tiers, work stretches, and checkpoint arbitration" for the full contract.
- Mining (#16 epic): `MiningJobBehavior` (`ai/mining`) is registered for `WorkJob.MINING` and delegates to `CompanionMiningController`, which tries a claimed Tunnel, then Branch, then Quarry Work Site before falling back to Scout's free-roam search (#31/#32/#33/#35 shipped one at a time; #34/Spelunk was retired instead - see "Delivery state"). Per-companion mining state (current target, an expiring set of recently-failed target positions shaped like `ai/pathfinding/JumpFailureTracker`) lives on `CompanionEntity.getMiningState()` rather than on `MiningJobBehavior` itself, because exactly one `MiningJobBehavior` instance is shared by every companion — see `IMPLEMENTATION.md`'s "Mining: Scout" section before adding a field to a `WorkJobBehavior` implementation.
- Work Sites (#36): Tunnel/Branch/Quarry (#32/#33/#35) get their origin, direction, and per-job settings from a claimed `worksite/WorkSiteMarkerBlockEntity` rather than a per-companion setting - the site is global and companion-agnostic, and owns its own excavation progress so any companion can claim, work, and release it. A site's `category` (`WorkJob`: Mining/Wood Cutting/Farming/Husbandry) and, for Mining, a nested `miningTask` (`WorkSiteJobType`: Tunnel/Branch/Quarry) are configured by the placing player only (`isPlacedBy`) through `client/gui/WorkSiteScreen`, opened by right-clicking the marker; the claim itself stays autonomous and single-claimant exactly as before, the screen just displays who currently holds it and offers a manual Release. `WorkSiteFinder.findClaimableSite` is the discovery query a future task's dispatch logic calls; `WorkSiteRegistry` backs it with an in-memory index of currently-loaded markers (populated from `WorkSiteMarkerBlockEntity.onLoad()`/`onChunkUnloaded()`) so discovery never needs to brute-force scan blocks, following the lesson in `IMPLEMENTATION.md`'s "Mining: Scout" section about unbounded world scans. #36 itself ships only the marker, its configuration GUI, claim/release/timeout lifecycle, and the discovery query - it does not yet wire a companion's own tick loop to scan and claim automatically, since no task has real work to do once claimed; that wiring lands with Tunnel (#32), the first consumer.
- Wood Cutting: `WoodCuttingJobBehavior` (`ai/woodcutting`) is registered for `WorkJob.WOOD_CUTTING` and delegates to `CompanionWoodCuttingController`, an opt-in (off by default) free-roam scan/approach/fell/deposit loop shaped like Mining Scout's but deliberately kept in its own package with its own state/failed-target-tracker/scan-loop rather than sharing any of `ai/mining`'s code or extending `CompanionMiningController` - an explicit request to keep the two jobs from becoming entangled while both are still under active development. Choppability is gated by `ItemTags.LOGS` plus the job's own whitelist/blacklist, exactly mirroring how Scout gates ore by its own ore tag/whitelist/blacklist, and the Work tab's already-shipped "Search Radius" slider/chip-picker card for Wood Cutting (`CompanionScreen`) needed no GUI changes at all - it was built generically ahead of any job consuming it. Felling only ever climbs straight up from wherever the initial radius scan found a log (not necessarily the trunk's base) one log per tick, deliberately ignoring the normal reach/distance gate once climbing has started; downward felling and leaf clearing are deliberately out of scope for this pass. A "Free-Roam Wood Cutting" toggle (mirroring Mining's own) gates this scan off once a companion should only ever work Grove Work Sites. See "Wood Cutting M6 - Grove Work Site" in `IMPLEMENTATION.md` for the Work Site task itself (a renewable-farm footprint, unconditional felling, and sapling replanting), which now exists and takes priority over this free-roam scan exactly like Tunnel/Branch/Quarry take priority over Mining's own Scout.
- Farming: `FarmingJobBehavior` (`ai/farming`) is registered for `WorkJob.FARMING` and delegates to `CompanionFarmingController` - deliberately built with no free-roam counterpart at all, unlike Mining and Wood Cutting, since farmland is never a naturally-occurring resource a companion could stumble on the way it stumbles on ore or a wild tree; only a claimed `FieldGeometry` Work Site is ever worked. Crop detection is generic rather than a hardcoded species list: any block extending vanilla's `net.minecraft.world.level.block.CropBlock` is recognized via its own public `isMaxAge`/`getCloneItemStack` methods, so a modded crop following that same convention (the standard way to add one) needs no mod-specific code here at all. Each site is configured with exactly one crop on the marker itself, not the companion's own Farming whitelist/blacklist chips (which stay inert, same as Mining's Search Radius stayed inert before Scout, and Farming's before this pass) - the site's configured crop always wins, mirroring how Grove already ignores Wood Cutting's whitelist/blacklist for felling. See "Farming M6 - Field Work Site" in `IMPLEMENTATION.md` for the till/plant/harvest/replant loop itself.
- Husbandry (#19): `HusbandryJobBehavior` (`ai/husbandry`) is registered for `WorkJob.HUSBANDRY` and delegates to `CompanionHusbandryController` - a claimed Work Site, like every other job. The marker stores its own width/length footprint (`husbandryWidth()`/`husbandryLength()`, editable via `WorkSiteScreen`, superseding an earlier bare-anchor-point design that read a per-companion Pen Radius slider instead) - `worksite/HusbandryGeometry.penBounds(site)` is the shared query every finder scans. `WorkSiteMarkerBlockEntity`/`WorkSiteScreen` already listed `HUSBANDRY` as a selectable marker category before this shipped (a leftover from the Foundation pass alongside every other job's settings UI) - this is the first thing to actually call `WorkSiteFinder.findClaimableSite(..., WorkJob.HUSBANDRY, ...)` and make that option live. Five independently-toggleable tasks (Collect Milk/Shear Wool/Collect Eggs/Breed Animals/Auto-Slaughter Surplus) share one `CompanionHusbandryState` target (an entity `UUID`, not a `BlockPos`, re-resolved fresh every tick since animals move) rather than one state object per task, mirroring Farming's single till/plant/harvest state shape for the same reason: a companion only ever acts on one animal at a time. A companion working one pen releases it once only Milk (or nothing) is left there and claims the next pen from a real FIFO queue - every Husbandry marker within Work Radius that currently has real work is flagged the moment that's first observed and stays flagged until served, so a companion works through waiting pens in the order they actually became ready rather than requiring a manual re-assignment each time. See "Husbandry M6" in `IMPLEMENTATION.md` for the per-task mechanics, the ownership-signal and per-species-threshold decisions, the breeding task's vanilla-tag-driven feed items, and the vanilla quirks (no milk cooldown, dead shears-via-`mobInteract` code path, timer-only egg-laying, no true ownership concept for farm animals) the implementation had to work around.
- Tunnel geometry, preview, and excavation (#32): Tunnel adds six job-agnostic ints to the marker (`width`/`height`/`length`, `offsetForward`/`offsetSide`/`offsetVertical`) behind one `WorkSiteIntField`-keyed setter/payload pair rather than six near-duplicate payloads, and `worksite/TunnelGeometry` turns those plus the marker's `FACING` into the actual dig volume - shared by the client preview and the companion's own digging, so the two can never compute a different volume. A "Show Preview" toggle in `WorkSiteScreen` (Mining/Tunnel only) flips a purely client-local, per-position flag in `client/debug/WorkSitePreviewState`, rendered by `client/debug/WorkSitePreviewRenderer` via vanilla's `DebugRenderer.renderFilledBox` - the same primitive `MiningDebugRenderer` already uses - live, since the Work Site screen isn't a pause screen and the world keeps rendering behind it. `CompanionMiningController` now tries a claimable Tunnel Work Site before falling back to Scout's free-roam ore search (a Work Site always wins once one exists), digging `TunnelGeometry.findNextUnclearedPosition` targets nearest-to-farthest and always breaking through regardless of tool tier (unlike Scout, a Tunnel has no alternate target to fall back to for a block in its fixed path), collecting everything mined - ore and common spoil alike - into cargo, and matching its equipped tool to whatever block it is actually clearing (shovel for dirt/gravel, axe for wood, pickaxe otherwise) rather than assuming pickaxe unconditionally like Scout can. A per-companion "Free-Roam Mining" toggle (reusing `WorkJobSettings.taskToggles`, the same mechanism Husbandry's checkboxes already use) can disable Scout's free-roam ore search entirely while leaving Tunnel Work Site work untouched, for a companion that should only ever work an assigned site rather than also wandering after loose ore. Tunnel always stays level and places no torches; descent, staircases, and protected positions are deferred to Branch.
- Branch geometry, preview, and shaft/branch excavation (#33): Branch reuses Tunnel's six geometry fields for each branch tunnel's own cross-section and the shaft's origin, adding `floorCount` and `branchesPerFloor` behind the same `WorkSiteIntField` mechanism. `worksite/BranchGeometry` computes a per-floor 3x3 shaft chamber, a mirrored branch-tunnel pair per floor (forward/side swapped relative to a plain Tunnel, since a branch travels along the marker's side axis), and a continuous spiral staircase column, all sharing `TunnelGeometry`'s forward/side/origin math; consecutive floors and consecutive branches on the same floor are always separated by a real, unmined 2-block gap rather than merging into one continuous opening. `CompanionMiningState` tracks which job type (`Tunnel`/`Branch`) an active site claim belongs to (`activeSiteTask`), letting `CompanionMiningController`'s target-validity/mine/approach dispatch generalize from a two-way Tunnel-or-Scout switch to a three-way one; the block-breaking method itself needed no Branch-specific twin; it never had any Tunnel-specific logic to begin with. `BranchGeometry` gained its own scan (shaft chamber before branches within a floor, matching Tunnel's connectivity-preserving depth-order reasoning), `contains`, and `approachWaypoint` - all scoped to shaft/branches only; the natural floor gap between floors is never part of the dig scope at all, per an explicit later user decision that the staircase's own 3x3 footprint is the only place a floor is ever dug through. The staircase's own footprint stayed fully unmined in this pass; building it - covered next - needed block placement, which didn't exist anywhere in this mod before it.
- Branch spiral staircase construction (#33): a claimed multi-floor site digs and builds one floor at a time, interleaved - `BranchBuildState.floorIndex` (created the moment the site is claimed) tracks which floor, and its `Phase` (`DIGGING`/`BUILDING`) tracks whether that floor's own shaft/branches or its own staircase segment is currently active. Once a floor's shaft/branches finish, `CompanionMiningController` immediately carves and builds that same floor's own vertical segment of `BranchGeometry.staircaseColumn` (`staircaseSegmentBounds`) before the next floor's shaft is ever touched, and the companion physically walks down through what it just built to reach it - per an explicit, live-tested user decision, the staircase's own 3x3 footprint is the *only* place a floor is ever dug through, so there is no separate connector, no patch-back phase, and nothing outside that footprint is ever disturbed. Each level is a solid central pillar plus one active tread cycling through all 8 non-pillar cells of the footprint (`Math.floorMod(topY - y, 8)`, a pure function of height needing no persisted cursor) - the 4 face-adjacent cells and the 4 diagonal corners, ordered as a single unbroken orthogonal ring so a full turn takes 8 levels - with every other cell left open air and the active tread always a plain block, never a vanilla stairs blockstate, matching an explicit user correction over an earlier 4-slot/stairs-blockstate design. Every cell is dug (reusing `tryMineTunnelBlock` verbatim); the pillar and the active tread are then placed (`tryPlaceStaircaseBlock`, this mod's first block-*placement* code anywhere). `StaircaseMaterials.selectMaterial` prefers cobblestone, else whichever other placeable solid block (excluding `FallingBlock`s, since the row below always stays undug until its own turn, and `EntityBlock`s) cargo holds the most of, fixed for the whole run once chosen; running out mid-build starts an always-available `StaircaseSupplyController` trip to the home chest (deliberately not `ai/work/CompanionBreakController`'s own break-gated trip) via `AssignedStorage.extract`. A real, persisted `complete` flag on `WorkSiteMarkerBlockEntity` (not the ephemeral `BranchBuildState`) marks a site done for good once its last floor's segment finishes, and `WorkSiteFinder.findClaimableSite` permanently excludes it - a genuine, previously-shipped intermediate design (patch a connector back in after building the whole staircase at once) hit an infinite reclaim-and-redo loop without this flag, since nothing before it stopped a released site from being claimed and restarted from scratch; the flag is kept in the final design as independently correct even though that specific mechanic no longer exists. It clears again only when a setter actually changes the job (task or any dimension), so a deliberate resize still makes a finished site claimable again.
- New combat sensing shared by multiple goals: extend/extract through `CompanionThreatSensor` rather than repeating world scans.
- Shared home placement rules: use `HomePositioning`, which returns an empty result unless the full standing box, support, fluids, loaded chunk, build height, and world border are valid.
- Cross-dimension home: define chunk/dimension loading and safe-placement behavior before changing dismissal/recovery; both currently require the companion and home to share a dimension.

## Documentation rules

Use this document for the system map, `IMPLEMENTATION.md` for detailed contracts and rationale, `README.md` for newcomer setup/product status, and `DEVELOPMENT.md` for build and validation detail. `AGENTS.md` is the compact agent routing/always-on guide; `CLAUDE.md` points Claude Code to the same sources.

When behavior or boundaries change, update all affected sources in the same change:

- this architecture document for package/runtime/state-flow changes;
- IMPLEMENTATION for non-obvious behavior, tuning, external API assumptions, and known defects;
- the README for visible features, prerequisites, setup, or current gaps;
- DEVELOPMENT for build or validation changes;
- AGENTS only for routing or truly always-on repository rules;
- mod metadata for the player-visible summary;
- no explanatory comments in hand-maintained source or configuration; use names and types locally and update the owning document for wider context.
