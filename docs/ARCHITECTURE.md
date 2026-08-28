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
| CI | One GitHub Actions job: JDK 21, then `./gradlew build` |
| Tests | None under `src/test` and no registered GameTests |
| Runtime assets | One English entity-name entry; UI text is otherwise constructed in Java |

## Delivery state

The repository history contains multiple milestone sequences, so an unqualified “M4” is ambiguous.

| Initiative | Implemented state |
| --- | --- |
| Original foundation/combat M0-M4 | Complete: entity scaffold, custom navigation, parkour gaps/drop shortcuts, reactive melee, inventory/equipment, ranged/adaptive combat |
| Combat hardening follow-ups | Complete in code: critical/sweep attacks, health/resource use, threat and escape sensing, swarm kiting, reachability, active defense, and last-stand behavior |
| Home Base & Companion Management M1-M5 | Complete in code: home state/UI, smart dismissal, owned-companion death recovery, idle home life, and home defense |
| Later quality-of-life work | Complete in code: release flow, rename/skins, visual armor toggles, lantern behavior, tether distance, bounded wander, and follow/chase stabilization |
| Home Base M6 chores | Not implemented: Crop Farming and Animal Gathering are stored toggles only |
| Chat/conversation | Placeholder tab only |

Other known product gaps are a missing survival acquisition/spawn flow, no standalone Guard mode, no behavior that uses the assigned base-storage container, same-dimension-only home return/recovery, no network distribution for custom skin files, hard-coded English UI/messages, and no automated gameplay tests.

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
    Navigation -->|debug payload, supported dev setup| Renderer
```

### Authority and side boundaries

- The server is authoritative for settings, inventory, targets, movement, release/dismissal, home assignment, and death recovery.
- `Dropzone.java` is common bootstrap code. It registers the entity, attributes, menu, and 16 server-bound payload types.
- Each mutating payload handler resolves the entity in the sending player's level and requires `companion.isOwnedBy(serverPlayer)`.
- `DropzoneClient.java` is `Dist.CLIENT`-restricted. It registers the entity renderer, menu screen, client debug payload, and world overlays.
- `CompanionScreen` is a plain client screen. `CompanionInventoryScreen` is backed by the server-authoritative `CompanionMenu`.
- `CompanionEntity.mobInteract()` references the client screen only inside an `isClientSide()` branch. Any new client-only reference in common code needs the same class-loading care or, preferably, a client event boundary.

## Bootstrap and event flow

### Mod bootstrap

`Dropzone` is the `@Mod("dropzone")` entry point. During construction it:

1. Registers `ModEntityTypes.ENTITY_TYPES`.
2. Adds the companion attribute-creation listener.
3. Registers `ModMenuTypes.MENU_TYPES`.
4. Adds common custom-payload registration.

Metadata is generated from `src/main/templates/META-INF/neoforge.mods.toml` by `generateModMetadata` and included in the main resources.

### Annotation-discovered events

- `DropzoneCommands` registers `/dropzone debugpath` and `/dropzone debugcombat` on the server command dispatcher.
- `BlockAssignmentListener` consumes the next server-side sneak-right-click after a player starts home or chest assignment.
- `CompanionDeathRecoveryListener` cancels ordinary death for a tamed companion, restores health and gear, and returns it to a same-dimension home when possible. Damage that bypasses invulnerability still kills it.
- `DropzoneClient` owns renderer, screen, debug-payload, and render-stage registration.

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
| `homebase/` | Two-step block assignment, home-position resolution, death recovery | NeoForge world events, entity home state |
| `inventory/` | Menu type, equipment-container adapters, slot rules, shift-click routing | entity equipment and 36-slot storage |
| `network/` | 17 payload records and codecs | common/client registration sites |
| `client/gui/` | Tabbed control screen and two-panel inventory screen | synced entity state and server payloads |
| `client/render/`, `client/skin/` | Player-model renderer and local PNG skin library | entity appearance data |
| `client/debug/` | Path and home-radius overlays | debug payload/cache and synced home data |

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
| Home | position, dimension, storage position, radius 8-64/default 16 | dismissal, recovery, home life, home defense; storage has no consumer yet |
| Home duties | Defend Home, Crop Farming, Animal Gathering | only Defend Home has runtime behavior |
| Appearance | name, opaque skin ID, four armor-hide flags | renderer and UI |
| Lantern | enabled toggle | flagless light-level reflex and off-hand equipment swap |

Home is intentionally not a selectable button. It represents the real “stationed at base” state reached by dismissal or recovery. Stay uses vanilla sitting and blocks movement; Home leaves the companion free to wander, sleep, and defend itself.

### State storage

State visible to the client is generally stored as `SynchedEntityData` and also written to NBT. This includes mode, stance, profile, tether, skin ID, lantern preference, armor visibility, home positions/radius, wander radius, and duty toggles. Custom name and vanilla equipment use inherited Minecraft persistence.

The 36-slot `SimpleContainer` is written beneath `CompanionInventory`. Indices `0..8` are the AI-visible hotbar; indices `9..35` are general cargo. The menu deliberately draws the cargo grid before the hotbar but maps them back to those semantic ranges.

Server-only or transient state is kept out of synced data when the client does not need it:

- `homeDimension` is server-only but NBT-persisted.
- `wanderAnchor` is server-only and re-captured when Wander is selected or restored.
- dismissal requests, well-fed regeneration timers, healing phases, goal-local timers, and jump failure memory are session/transient state.
- pending block assignments are held in a static per-player map and are not persisted or cleaned on disconnect.
- debug toggles are static, server-process-wide, and reset on restart.

When adding persistent state, define a safe default, decide whether the client needs synchronization, save it, load it defensively for older/malformed saves, and preserve behavior for saves where the key is absent.

## AI scheduling

The project uses vanilla `GoalSelector`; lower numbers have higher priority. Flags such as `MOVE` and `LOOK` determine conflicts. An already-running goal is preempted only by a strictly higher-priority compatible goal. Several priority choices are therefore correctness constraints, not presentation order.

### Action goals

| Priority | Goals | Role |
| --- | --- | --- |
| 0 | `FloatGoal` | Water survival |
| 1 | `SitWhenOrderedToGoal` | Stay-mode immobilization |
| 2 | Emergency Retreat; Weapon Selection; Target Reachability; Active Defense; Lantern | Critical retreat plus mostly flagless pre-combat/reflex work |
| 3 | Kiting | Swarm response; must lose to retreat and beat normal attacks |
| 4 | Melee Attack; Ranged Attack; Health Eating; Dismissal | Mutually gated active work; dismissal waits rather than interrupting an active peer |
| 5 | Follow | Follow-mode locomotion |
| 6 | Equipment Upgrade | Flagless equipment improvement |
| 7 | Wander | Bounded Wander-mode locomotion |
| 8 | Bed Sleep | Home-mode idle life; preempts idle home wandering |
| 9 | Home Wander | Lowest-priority Home-mode movement |

### Target goals

| Priority | Goal | Eligibility |
| --- | --- | --- |
| 1 | Defend Owner | Defensive and above |
| 2 | Assist Owner | Reactive and above |
| 3 | Self Defense | Defensive and above |
| 4 | Defend Home | Home mode plus enabled duty and home radius |
| 5 | Hunt Hostiles | Aggressive stance |

Target selection decides whether and whom to fight; melee/ranged action goals decide how to fight. Combat profile is separate from stance. Stance gates acquisition, but the current target-goal continuation paths do not all recheck stance, so switching to Passive mid-fight does not reliably stop the active fight. Same-owner ally checks also depend on resolving the live owner and fail while that owner is offline. Both are documented defects in `IMPLEMENTATION.md`.

Changing flags, priorities, `canUse()`, or `canContinueToUse()` requires reviewing the full tables, not just the edited class.

## Pathfinding

`CompanionPathNavigation` replaces `GroundPathNavigation`'s `WalkNodeEvaluator` with `CompanionNodeEvaluator` and raises the visited-node multiplier to account for extra branching.

The pipeline is:

1. Vanilla walking neighbors are generated unchanged.
2. `CompanionNodeEvaluator` appends straight/diagonal landing candidates two or three blocks away when an intermediate gap exists. It allows same-height landings and descending shortcuts within `SAFE_FALL_HEIGHT`, checks path type/headroom, assigns a jump penalty, and ignores recently failed edges.
3. A* returns an ordinary Minecraft `Path` containing some non-adjacent node pairs.
4. `PathExecutionController` detects those edges during navigation ticks, validates live landing support, centers the takeoff, triggers a normal mob jump, and adds the minimum horizontal velocity needed for the distance/drop.
5. Landing position and maximum airborne time determine success. Failure is recorded for 15 seconds and navigation is stopped so the owning goal recomputes a route without that edge.

Entity-target paths use the target's last grounded block while the target is airborne, reducing transient follow/chase paths into gaps. Movement restrictions use vanilla `Mob.restrictTo`: Home uses the home position/radius and Wander uses its captured anchor/radius. The restriction is a 3D sphere even though the debug overlay draws a horizontal circle.

Path debugging sends a client-bound payload from navigation only when the physical process is a client, matching the current integrated-server test target. Dedicated-server support would require moving that registration/sending boundary into common code and validating real multiplayer behavior. The evaluator's fresh jump-node representation and the debug label's custom-name side effect are documented in `IMPLEMENTATION.md`.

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

`CompanionScreen` opens locally after an owned empty-hand interaction and contains:

- Chat: placeholder.
- Behavior: mode, stance, combat profile, wander radius, tether distance, lantern, release, and the entry to Inventory.
- Inventory: sends an open-menu request; the server opens `CompanionMenu` and the client transitions to `CompanionInventoryScreen`.
- Home Base: home/storage assignment, home radius, client-only radius overlay, duty toggles, and Return to Home.
- Customize: local skin scan/search/preview plus rename.

The plain screen reads synced entity data and does not directly mutate authoritative gameplay state. Several controls immediately rebuild from the old synced value after sending a packet, so their labels can remain stale until a later rebuild; see `IMPLEMENTATION.md`.

### Inventory

`CompanionMenu` is a two-panel 352+ pixel layout using vanilla slot/container mechanics:

- Companion: main hand, off hand, four armor slots, 27 cargo slots, and 9 hotbar slots.
- Player: four armor slots, off hand, 27 inventory slots, and 9 hotbar slots.

`stillValid()` requires the companion to be alive, owned by the player, and within four blocks. Equipment adapters route changes through `LivingEntity.setItemSlot()`, preserving attributes and the entity's main-hand synchronization hook. Shift-click routing is deliberately asymmetric and encoded through fixed menu index ranges; changing slot construction order requires changing every matching range.

### Payloads

The `network` package has 17 records: 16 server-bound control/action payloads and one client-bound path-debug payload. Payloads use registrar protocol version `"1"`. Records only encode values; authority checks and effects live in `Dropzone` or the client bootstrap.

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

`SkinLibrary` lazily scans `<game directory>/dropzone/skins/classic` and `slim`, creates the directories if absent, sanitizes filenames into resource IDs, and registers dynamic textures. The model shape comes from the folder. Only the opaque skin ID is synced; PNG contents remain local, so multiplayer clients need matching files or see Steve. Refresh and sanitized-ID collision limitations are recorded in `IMPLEMENTATION.md`.

## Build and validation

The supported baseline is a full JDK 21. Gradle itself must start on a modern JDK, and NeoForm artifact creation needs the Java compiler; a Java 21 JRE can start Gradle but fails later because `javax.tools.JavaCompiler` is unavailable.

The compatibility target is Minecraft 1.21.1 plus NeoForge 21.1.248, matching both `gradle.properties` and the deployment server/maintainer CurseForge profile. The generated dependency range is currently `[21.1.248,)`; treat later NeoForge builds as unverified until tested rather than assuming that range is a compatibility guarantee.

Primary commands:

```text
gradlew build
gradlew runClient
gradlew runServer
gradlew gameTestServer
gradlew runData
```

Only `build` is run in CI. `gameTestServer` is configured by the NeoForge template but currently has no GameTests and is expected to fail/exit without them. Behavior work therefore needs a focused `runClient` smoke test in addition to compilation.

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
- There is no automated regression coverage for save compatibility, packet authorization, goal scheduling, menu indices, or gameplay behavior.
- Jump candidates bypass the evaluator's coordinate cache, allowing duplicate A* states and repeated-coordinate cycles until the visited-node budget is exhausted.
- Healing temporarily moves live menu stacks without reserving their slots, allowing item loss and free-regeneration edge cases.
- Home placement validates only the feet block, and failed search falls back to the original unsafe position.
- Bed discovery can perform 149,769 block-state reads in one tick at maximum radius and assumes vanilla bed properties.
- Passive transition, offline ally detection, pending-assignment consumption, stale control labels, and path-debug name restoration have known correctness gaps detailed in `IMPLEMENTATION.md`.
- Much UI text is hard-coded rather than translated through language keys.
- The assigned base-storage position is synced/persisted and shown in the UI, but no goal reads it yet.
- Dismissal and death recovery deliberately skip cross-dimension teleportation.
- Pending home/chest assignment survives in memory across disconnect and is keyed to a runtime entity ID; it is intentionally lightweight but not durable.
- Client-bound path debug is not dedicated-server-ready.
- Skin selections are IDs without asset distribution.
- Hand-maintained source and configuration intentionally contain no explanatory comments. Architectural rationale belongs in `IMPLEMENTATION.md` and validation requirements belong in `DEVELOPMENT.md`; generated Gradle wrappers and documentation are exempt.

### Intended extension seams

- New behavior modes: add the enum value, synced/NBT compatibility, UI control if player-selectable, and separately gated goals.
- New home duties: use `HomeDuty` plus entity storage/UI/payload, then implement an explicit Home-mode goal. Crop Farming and Animal Gathering already have the storage half only.
- Base storage: reuse `getHomeChestPos()` and validate the live block entity/container before any duty transfers items; the stored coordinate alone is not proof the container still exists.
- Chat: replace the placeholder branches in `CompanionScreen`; no dialogue model or server protocol exists yet.
- New combat sensing shared by multiple goals: extend/extract through `CompanionThreatSensor` rather than repeating world scans.
- Shared home placement rules: centralize them in `HomePositioning`, but address its documented headroom, support, bounding-box, and failure-result gaps before treating it as a safety guarantee.
- Dedicated multiplayer debug: register the client-bound payload in common code and verify recipient selection on a real dedicated server.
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
