# Implementation contracts and rationale

This document owns the detailed behavior, constants, compatibility assumptions, and failure modes that are not obvious from names and types alone. `ARCHITECTURE.md` owns the system map, `DEVELOPMENT.md` owns validation, and hand-maintained source and configuration intentionally contain no explanatory comments.

The descriptions below are current-state documentation. A known defect is described as a defect rather than restated as intended behavior.

## Source policy

- Keep Java, Groovy build logic, properties, metadata templates, ignore rules, attributes, and launcher scripts free of explanatory comments. Generated Gradle wrapper scripts and documentation are exempt.
- Use names and types for local intent. Put cross-class contracts, external API assumptions, tuning rationale, and known limitations here.
- Do not preserve milestone diaries, debugging transcripts, issue conversations, or claims that merely paraphrase the next statement.
- When implementation changes invalidate a section, update this document in the same change.

## Entity and lifecycle contracts

`CompanionEntity` is a persistent `TamableAnimal`, never despawns because of player distance, cannot breed, and does not treat any item as vanilla breeding food. It has vanilla equipment slots plus a separate 36-slot `SimpleContainer`.

An untamed companion is claimed by an empty-hand interaction. Claiming calls vanilla `tame(player)` and selects Follow mode. An empty-hand interaction by the owner opens the client control screen; a non-empty hand delegates to vanilla interaction.

Release performs these mutations:

- clears tame state and owner UUID;
- clears home position, home dimension, and base-storage position;
- restores the default home radius and disables every home duty;
- selects Wander mode at the release position;
- leaves name, skin, armor visibility, lantern preference, combat stance/profile, tether distance, wander radius, equipment, and carried inventory intact.

Released companions use ordinary death. All equipped items have a guaranteed drop chance and the separate 36-slot inventory is dropped through `dropCustomDeathLoot`.

Ordinary lethal damage to a tamed companion is canceled during `LivingDeathEvent`. The listener restores full health, clears the current target and last attacker, preserves equipment and inventory by preventing the vanilla death pipeline, and sends a custom owner message. Damage tagged `BYPASSES_INVULNERABILITY`, including void and command-kill damage, proceeds normally. If a home exists in the current dimension, recovery teleports there and selects Home mode; otherwise recovery occurs in place. Cross-dimension recovery is not implemented.

## Player-facing state

Movement mode and combat stance/profile are independent.

| State | Values | Default and behavior |
| --- | --- | --- |
| Mode | Follow, Stay, Wander, Home | Synced default Wander; claiming selects Follow. Stay uses vanilla ordered sitting. Wander captures the current position as its anchor whenever selected. Home is entered by dismissal or recovery and is not a selectable Behavior button. |
| Stance | Passive, Defensive, Reactive, Aggressive | Reactive. Each tier adds target-acquisition sources: self/owner defense, owner assistance, then proactive hostile hunting. |
| Profile | Melee, Ranged, Adaptive, Melee-First | Melee. Profile chooses weapon category and attack mechanics after a target exists. |
| Tether | 12, 32, or 64 blocks | 12 blocks, matching vanilla tame-animal teleport behavior. |
| Home radius | 8 through 64 | 16. Setter clamps on the entity. |
| Wander radius | 8 through 64 | 24. Setter clamps on the entity. |
| Home duties | Defend Home, Crop Farming, Animal Gathering | All false. Only Defend Home has runtime behavior. |
| Name | Up to 32 encoded characters | Empty clears the inherited custom name. The server trims whitespace and applies the length cap. |
| Skin ID | Up to 64 encoded characters over the network | Empty selects Steve. The server treats the value as opaque. |
| Lantern | Enabled/disabled | Disabled. |
| Armor visibility | One flag for each armor slot | Visible. Hiding is render-only and does not remove equipment or attributes. |

Selecting Passive clears the active target, clears aggression, stops combat navigation, and makes target-goal continuation fail. Emergency retreat and its last-stand attack also stop on a Passive transition. Ordinary out-of-combat healing remains available.

Same-owner ally detection compares stored owner UUIDs rather than live owner entity objects, so it continues to protect companions while the owner is offline. Target selection also refuses to intentionally attack any tamed animal.

## Synced and persisted state

Client-visible settings use `SynchedEntityData`; durable settings are paired with NBT. Enum values are saved by name and invalid stored names fall back to their compatibility defaults.

| NBT key | Value | Missing/invalid behavior |
| --- | --- | --- |
| `Mode` | enum name | Wander |
| `Stance` | enum name | Reactive |
| `Profile` | enum name | Melee |
| `TetherDistance` | enum name | 12-block default |
| `SkinId` | string | empty |
| `LanternEnabled` | boolean | false |
| `ArmorHiddenHead`, `ArmorHiddenChest`, `ArmorHiddenLegs`, `ArmorHiddenFeet` | booleans | false |
| `HomePos` | block position | no home |
| `HomeDimension` | dimension resource location | null; a home without a valid dimension cannot be used for return/recovery |
| `HomeChestPos` | block position | no assigned storage |
| `HomeRadius` | integer | 16; loaded values are clamped to 8-64 |
| `WanderRadius` | integer | 24; loaded values are clamped to 8-64 |
| `DefendHome`, `CropFarming`, `AnimalGathering` | booleans | false |
| `CompanionInventory` | container tag | empty 36-slot inventory |

`homeDimension` and the Wander anchor are server-only. The Wander anchor is not saved separately; restoring `Mode=WANDER`, including the missing-key compatibility default, calls `setMode` and captures the loaded entity position. Dismissal requests, well-fed timers, consumption phases, goal timers, path execution state, jump failure memory, and pending block assignments are transient. Skin IDs are capped to 64 characters both for network mutations and NBT loads.

## Attributes and equipment

The entity registers 20 maximum health, 0.3 movement speed, 4 attack damage, and 64 follow range. It also registers the player-oriented attack-speed, sweeping-damage-ratio, and entity-interaction-range attributes at their vanilla defaults because the melee implementation consumes them.

Only inventory indices `0..8` are AI-visible hotbar slots. Cargo indices `9..35` are storage. Weapon, healing-item, potion, arrow, shield, and lantern searches intentionally use either the hotbar or the full inventory according to the owning helper.

Changing the main hand calls `syncOffhandShieldToWeaponCategory`. A ranged main hand stows an off-hand shield when space exists. A melee main hand equips the first available shield when the off hand is empty. A full inventory can postpone either transition rather than discarding an item.

Equipment upgrade checks run every 20 ticks while a non-Passive companion has a target. The goal may replace equipment with a better compatible item from inventory. Weapon selection also runs every 20 ticks before attack goals are evaluated.

## Goal scheduling

Minecraft `GoalSelector` uses lower numbers as higher priority. A running goal is preempted only by a strictly higher-priority goal that conflicts on flags and is interruptible. Equal-priority goals do not preempt one another.

Action priorities and target priorities are listed in `ARCHITECTURE.md`. The load-bearing relationships are:

- Float and ordered sitting outrank every custom movement behavior.
- Emergency retreat at priority 2 preempts kiting and normal attacks.
- Kiting at priority 3 preempts normal melee/ranged attacks when a third reachable chaser appears.
- Melee, ranged, ordinary healing, and dismissal share priority 4. Their own conditions make them mutually exclusive or intentionally force dismissal to wait for active combat/healing.
- Follow, equipment upgrade, bounded Wander, sleep, and Home wandering occupy progressively lower priorities.
- Home defense outranks aggressive hunting so its home-radius continuation rule can preempt unrestricted hunting.

Weapon selection, target reachability, active defense, and lantern handling are flagless side-effect checks. Their numeric priority primarily controls evaluation order rather than flag ownership.

## Combat behavior and tuning

| Behavior | Current tuning |
| --- | --- |
| Proactive hostile hunting | 16-block acquisition radius, Aggressive only |
| Ranged attack | 50-block attack radius |
| Melee threat sensing | 24 blocks |
| Ranged threat sensing | 32 blocks |
| Reachability replacement | check every 20 ticks; require 3 consecutive unreachable results |
| Active defense | scan 6 blocks and strike the nearest reachable chaser when attack cooldown permits |
| Swarm kiting | enter with 3 reachable chasers; leave at 2 or fewer; refresh every 10 ticks; path-check at most 8 candidates |
| Emergency retreat | below 35% health, a current target, and at least 2 hostiles within 10 blocks |
| Ordinary healing | starts below 50% health, then continues the healing bout until full; checks every 20 ticks |
| Well-fed regeneration | 600 ticks; heal 1 point every 80 damaged ticks |

`CompanionThreatSensor` gathers monster distance, ranged capability, and line of sight. Melee reachability first accepts targets already inside interaction range, then returns false immediately without line of sight, otherwise performs a synchronous navigation search. Treating no line of sight as no path avoids expensive failed searches against walled hordes, but also rejects a navigable target around a corner. Callers intentionally inherit that approximation.

Adaptive uses ranged combat for a far visible target and melee for a close target, with reachability able to force ranged combat. Melee-First uses melee whenever the target is considered reachable and ranged only as the unreachable fallback. Ranged never melees; Melee never intentionally equips a ranged weapon.

Kiting considers only monsters actively targeting the companion and considered melee-reachable. It faces the primary target, attacks the nearest in-range chaser, stops navigation, and chooses among backward and sideways strafes by checking up to three walkable blocks.

Emergency retreat searches up to five away-position candidates in a 16-by-8 search region and moves at 1.2 speed. It retries a failed path start for at most 20 ticks and declares itself trapped if it moves less than 0.5 blocks over a 10-tick sample. A trapped companion heals in place, marks itself aggressive, and performs last-stand attacks against the weakest visible in-range attacker within 6 blocks. During consumption it may continue retreating at 0.6 speed.

Melee damage applies enchantment modification, vanilla-like critical conditions and 1.5 damage scaling, knockback, post-attack enchantment effects, and sweep attacks when the attack is at least 90% charged, grounded, not critical, moving slowly, and holding an item with the sword-sweep action. Secondary sweep targets use the interaction-range attribute and exclude recognized allies and marker armor stands.

Ranged combat uses the best-damage arrow found in hotbar indices `0..8`; when none exists it creates a normal arrow without consuming inventory. The launch solver models arrow drag `0.99` and gravity `0.05`, performs 24 binary-search iterations for the vertical component, uses speed `drawPower * 3`, and marks a full-power shot critical.

## Healing transaction

Healing chooses from hotbar indices `0..8`. It snapshots one matching item and runs a 10-tick splash/lingering windup or the item's normal food/potion duration without moving live inventory or hand stacks. At completion it verifies that the original slot still contains the same item and components, then atomically removes exactly one. Moving or replacing the item during the timer cancels consumption without an effect.

Splash and lingering potions are thrown downward at velocity `0.35`. Food delegates completion to the item's vanilla `finishUsingItem` contract and grants the well-fed window only when the returned stack proves consumption occurred. Drinkable potions apply their contents through the entity helper and return a glass bottle. Container/remainder items are inserted into companion storage; if storage is full they are dropped at the companion rather than discarded.

Two goals own separate `CompanionHealingConsumption` instances: ordinary healing and emergency retreat. Goal `stop` calls `cancel` so a preempted attempt clears its pending snapshot without mutating inventory or applying an effect.

## Navigation and jump execution

`CompanionPathNavigation` uses `CompanionNodeEvaluator` with `CompanionPathFinder`, enables passing and opening doors, and triples the vanilla visited-node budget. Entity paths use the target's most recent grounded block while it is airborne, held in a weak-key map.

The evaluator first retains every vanilla walking neighbor, then considers 2- and 3-step landings in all eight horizontal directions. It only proposes a jump when an intermediate position is not `WALKABLE`, the two-block-high rough arc is collision-free, and the first non-open landing found at or below takeoff height is `WALKABLE`. Descending landings are bounded by the entity's fixed safe-fall height of 3. Every coordinate uses the evaluator cache, preserving one A* state per position and rejecting already-closed candidates.

The pathfinder recognizes a horizontal edge of at least two blocks as a gap jump and multiplies only its A* traversal cost by 4. Geometric walked distance remains unchanged for maximum-range enforcement. This preserves the previous base distance plus `3 * distance` jump penalty without mutating the shared destination node's normal walking malus.

Execution recognizes a jump when consecutive path nodes differ by at least two horizontal blocks. It starts sprinting one node before takeoff, normally requires 0.35 blocks of run-up past the takeoff center, and waives that check for an immediate chained jump. Before launch it rejects a missing solid-render floor, centers the entity on takeoff, points it at the landing, and clamps horizontal speed between the simulated minimum and 125% of that minimum.

The vertical simulation uses gravity `0.08`, drag `0.98`, initial jump velocity `0.42`, and an 80% airtime safety margin. A landing within 1.2 blocks of the target is accepted, horizontal momentum is zeroed, and the entity is centered on the landing block. Controlled jumps reset fall distance while airborne and fail after 24 ticks. Failed edges are excluded for 15 seconds and navigation stops so the owning goal can recompute.

`JumpFailureTracker` keys failures by an exact pair of packed source/destination positions. It uses Minecraft's monotonic millisecond clock, removes the queried edge when expired, and prunes all expired entries whenever a new failure is recorded.

Path-debug payloads are registered in common code and emitted from the logical server, including on a dedicated server. The command is a per-player session toggle available only to permission-level-2 players. Each companion publishes at most once every five ticks to enabled players tracking its chunk, within its entity tracking range, with permission rechecked at send time and once per second globally. Snapshots retain at most 128 nodes beginning immediately before the live next node. The clear payload removes one entity or the whole cache; disabling sends it immediately. A common sink defaults to no-ops and receives client cache handlers behind client-only registration. Entity unload, login, logout, player recreation, and dimension changes clear relevant client state; entries also expire after five seconds. Debugging renders path state and logs jump details without reading or mutating the entity custom-name field.

## Home assignment and lifecycle

Starting Home or Base Storage assignment stores one transient record per player UUID containing the companion UUID, assignment type, the player's starting dimension, and a two-minute server-tick deadline. Starting another assignment atomically replaces the first. A server-tick sweep expires records at their deadline and notifies online players; lookup also enforces deadline and dimension as a defensive backstop. Server shutdown clears the map.

Completion listens for a server-side sneak-right-click and rechecks that the companion still exists in a loaded server level and is owned by that player. Home stores the position adjacent to the clicked face. Base Storage stores the clicked block position and accepts block entities implementing `Container`. Successful assignment removes the exact record and cancels normal block interaction.

Invalid Base Storage clicks and home clicks without a safe standing result report the problem and leave assignment armed. Logout, player dimension change, companion unload/removal, release, real death, timeout, missing companion, and ownership loss cancel the record. Online cancellation paths provide action-bar feedback. Companion references use persistent UUIDs rather than runtime entity IDs, so entity-ID reuse cannot redirect an assignment.

Dismissal requires a pending request, a home, and a currently resolvable owner. It tries up to five random destinations away from the owner within a 20-by-8 search region. Path start is retried up to 20 times. The companion vanishes when line of sight to the owner breaks or distance reaches 24 blocks, with an immediate fallback when no walk-away route starts. Teleport occurs only when the stored home dimension equals the current dimension; successful arrival selects Home mode.

`HomePositioning` searches the requested block through 16 blocks above it. A result requires a loaded in-bounds chunk, a floor that can support the companion, the companion's complete standing bounding box free of block/entity collision and fluids, and containment inside the world border. Failure returns an empty result. Home assignment remains armed, dismissal reports a blocked home without teleporting, and death recovery occurs in place.

## Home idle behavior

Home movement uses vanilla `Mob.restrictTo` with the stored home and radius. The restriction is a three-dimensional sphere. The radius overlay is only a horizontal client rendering.

At night (`dayTime % 24000 >= 13000`), the sleep goal queries the server's Home POI index every 100 ticks for the nearest bed within Home Radius and from two blocks below home through six blocks above it. It then walks within 2 blocks and sleeps at the head half. A visible monster within Home Radius is checked every 10 ticks and wakes it; wake cooldown is 100 ticks.

Candidate POIs must report themselves as beds and expose the facing and occupied properties required by Minecraft's sleeping lifecycle. Compatible modded Home POIs work; incompatible custom beds are ignored without reading absent properties or throwing.

Home wandering is lower priority than sleeping and remains bounded by the home restriction. Defend Home requires Home mode, the duty toggle, a non-Passive stance, a valid home, and a target inside the live radius. It gates both acquisition and continuation to prevent a home-defense target from being chased beyond the boundary.

## Lantern behavior

The lantern reflex checks once every 20 ticks. When enabled and awake, raw local brightness at or below 7 requests a normal or soul lantern in the off hand. After brightness rises, the lantern remains equipped for 900 ticks before being stowed. Sleeping or disabling the feature requests immediate stowage.

Equipping first finds a lantern anywhere in the 36-slot inventory. A displaced off-hand item is stored only if an empty inventory slot exists. Unequipping likewise requires an empty slot. A full inventory leaves current equipment unchanged and the next periodic check retries.

## Inventory menu contracts

Menu indices are load-bearing:

| Menu indices | Contents |
| --- | --- |
| `0..5` | Companion main hand, off hand, head, chest, legs, feet |
| `6..32` | Companion cargo, backed by container indices `9..35` |
| `33..41` | Companion hotbar, backed by container indices `0..8` |
| `42..46` | Player head, chest, legs, feet, off hand |
| `47..73` | Player main inventory |
| `74..82` | Player hotbar |

The two panels reuse vanilla 176-by-166 inventory geometry with an 8-pixel gap. `stillValid` requires a living companion, ownership, and Minecraft's `canInteractWithEntity(companion, 4)` predicate: the player's entity-interaction reach plus a four-block allowance. The open-menu payload enforces the same predicate before creating the menu.

Equipment slots call `LivingEntity.onEquipItem` before updating their container so attribute/equip transitions occur. Armor slots accept only their matching equipment category and have stack size one; hand slots use normal stack limits. Companion equipment storage is adapted through `EquipmentSlotContainer`, ensuring main-hand changes pass through `CompanionEntity.setItemSlot`.

Shift-click from any companion slot or player armor slot moves into the player's main inventory/hotbar. Shift-click from player inventory first fills an empty matching off-hand or armor slot on the companion, then the corresponding player slot, otherwise shuffles between player inventory and hotbar. It intentionally does not infer arbitrary main-hand equipment and does not route general items into companion cargo.

The companion's hotbar and hand slots remain live during AI healing. A player may move items freely; the pending use succeeds only if its original source slot still contains a matching item at completion.

## Control screen and client state

`CompanionScreen` is not backed by a server menu. It applies mode, stance, profile, tether, lantern, duty, radius, skin, and name changes optimistically to the client replica before sending owner-only payloads, so rebuilt labels and rapid toggles use the latest local selection. The server remains authoritative and validates each mutation independently.

Home-radius and Wander-radius sliders send values without rebuilding. Home-radius visibility is client-local. Home and storage assignment close the screen after arming the server-side interaction. Release uses a two-click local confirmation before sending its irreversible payload and closing.

The inventory screen is a real `AbstractContainerScreen` over `CompanionMenu`. Armor-hide controls send separate payloads and only affect rendering. Entity previews use scissoring and model transforms rather than spawning a second entity.

### Work tab (Milestone 6 Foundation)

The Work nav item and its per-category card are real, entity-backed settings, not a mock. `WorkCategoryDef` (job, label, icon, one field, up to three sliders, task-toggle labels, item chip groups) is a fixed table for all seven `WorkJob` values (Mining, Fishing, Farming, Husbandry, Wood Cutting, Cooking, Crafting) and only supplies presentation metadata; every mutable value it describes now lives on `CompanionEntity`. `WorkCategoryState` is rebuilt fresh from the entity each time the active category's card is built (`new WorkCategoryState(companion, def)`) — it is a read-only snapshot for rendering, never the source of truth. `CompanionScreen.buildWorkJobList()` reads `companion.getWorkJobOrder()` directly instead of holding its own list, and `activeWorkJob` (a plain `WorkJob` field) is the only piece of screen-local, non-persisted Work-tab state — which category's card is currently open, matching how `activeTab` itself is never persisted.

`CompanionEntity` stores, per `WorkJob`: an enabled flag (one `Boolean` `SynchedEntityData` field per job, dispatched through `isJobEnabled`/`setJobEnabled` — an exhaustive `switch`, the same shape as `isDutyEnabled`/`setDutyEnabled`), the priority order (one comma-joined `String` of `WorkJob` names, parsed via `WorkJob.valueOf` with a decode-failure fallback to `List.of(WorkJob.values())`, the same forward/backward-compatible convention `TetherDistance` already uses), and per-job settings (one compact `String` field per job decoded through `WorkJobSettings`, a `record(int fieldIndex, int[] sliderIndices, boolean[] taskToggles)` with a semicolon/comma-delimited `encode()`/`decode()` pair that falls back to `WorkJobSettings.EMPTY` on any malformed or wrong-part-count input rather than throwing). Item whitelist/blacklist sets are one `String` field per list a job actually has — Mining/Farming/Wood Cutting get both, Cooking/Crafting get whitelist-only, Fishing/Husbandry get neither — comma-joined `ResourceLocation` strings decoded to `Set<ResourceLocation>`; `workJobWhitelistAccessor`/`workJobBlacklistAccessor` return `null` for a job/list combination that doesn't apply, and every getter/setter checks that before touching `SynchedEntityData`. `WorkJobSettings` arrays are not content-compared by the generated record `equals()` — anything that needs to compare two instances (tests included) must compare `fieldIndex()` and use `Arrays.equals` on the two array components individually, not rely on `WorkJobSettings.equals()`.

Item chip groups are not hardcoded strings: `WorkChipGroupDef` carries an `ItemCategory` enum whose `candidates()` scans `BuiltInRegistries.ITEM` against a `Predicate<Item>` — a NeoForge convention tag (`c:ores`, `c:crops`, `c:foods`), the vanilla `ItemTags.LOGS` tag, or `item -> true` for Crafting's full-registry pool — so modded items appear automatically without any mod-specific code. Selections are stored as `ResourceLocation` (registry id), not `Item` references. Picking an item replaces the category card with a searchable `ItemCandidateGrid` (already-selected items excluded) via `CompanionScreen.itemPicker`; Cancel or a pick both return to the normal card, and a pick/removal sends `SetWorkJobItemPayload` (job, blacklist flag, item id, added/removed) before applying the optimistic local update.

Every `FieldRow` (Mode/Stance/Profile in Behavior, and each Work category's own field) opens a full-option list via `CompanionScreen.fieldPicker`, replacing the card content the same way the item picker does, rather than cycling through options on repeated clicks.

Dragging a `WorkJobRow` by press-drag-release reorders `companion.getWorkJobOrder()` and sends `SetWorkJobOrderPayload` on release; while dragging, `CompanionScreen.renderWorkDragOverlay` draws a floating ghost of the row following the cursor and an insertion line at the computed drop index, reading live mouse position each frame rather than driving the drag through `mouseDragged`. Enable All/Disable All below the job list send a single `SetAllWorkJobsEnabledPayload` that flips all seven jobs in one round trip rather than one payload per row.

#### Why job dispatch is one shared `Goal`, not one per job

The player can reorder the job-priority list live, but vanilla `GoalSelector` priorities are plain integers assigned once in `registerGoals()` — they cannot be reassigned per-tick to track a live reorder, and `GoalSelector` has no re-registration API. Registering one `Goal` per job at a priority reflecting its list position (the naive approach) would require re-registering goals on every drag, which isn't supported.

The resolution: every future job behavior shares one vanilla priority slot (10, directly below Home Wander's 9 — purely additive) and one real `Goal`, `ai/work/CompanionWorkGoal`. That goal does not know how to mine or farm; it holds a reference to a small static `ai/work/WorkJobBehaviorRegistry` (`EnumMap<WorkJob, WorkJobBehavior>`, fixed at 7 entries, populated once at class-init by each job's own static registration call — the same risk profile as `ModEntityTypes`'s `DeferredRegister`, not a per-entity or per-tick-growing structure) and, on a throttled interval, asks the pure function `ai/work/WorkJobScheduler.selectEligibleJob(order, enabled, domainReady)` which registered, enabled job — walked in the player's live priority order — is both enabled and `WorkJobBehavior.isDomainReady()`. Each future per-job issue implements `WorkJobBehavior` and registers itself; none of them ever touch `registerGoals()` or vanilla priorities again. `WorkJobScheduler` takes no Minecraft types beyond `WorkJob` itself, so it is covered by plain JUnit 5 tests (`WorkJobSchedulerTest`) using fake predicates rather than a running game.

`WorkJobBehaviorRegistry` was empty at Foundation ship time, so `CompanionWorkGoal.canUse()` correctly always returned false — the goal was real, wired at priority 10, and evaluated on a schedule, but nothing ran, which was intentional: Foundation shipped the dispatch mechanism, not any job's behavior. `WorkJob.MINING` is the first entry registered into it (see "Mining job (#16)" below); the other six jobs are still unregistered and stay inert the same way.

`ai/work/TickThrottle` (a `lastTick` field plus `ready(now, intervalTicks)`) centralizes the `lastCheckTick`/`level().getGameTime()` throttling idiom already hand-rolled by `CompanionLanternGoal` (20 ticks), `CompanionTargetReachabilityGoal` (20-tick cooldown), and `CompanionPathNavigation`'s debug-packet throttle (5 ticks). `CompanionWorkGoal` constructs its `TickThrottle` with `companion.getId() % 40` as the initial offset and evaluates every 40 ticks (2 seconds), so many companions' evaluations land on different ticks instead of all spiking together. Every future job behavior that needs its own "don't rescan the world every tick" gate should reuse `TickThrottle` rather than hand-rolling another `lastCheck` field. Foundation itself does no world scanning — there is no job behavior yet to scan for anything — so it force-loads no chunks; this is documented here as a standing constraint for every future job behavior: read only already-loaded/ticking chunks, never force-load one just to check it.

### Work Site Marker foundation (#16, redone)

An earlier version of this section described Mining scanning a bounded volume for already-exposed ore. That design didn't match what the mod actually needed — the real spec (Peter's, provided directly, including a diagram) has the companion carve real tunnels from a player-placed physical marker, with persisted per-companion progress and multiple companions able to share one site. That version's code (`MiningPattern`, `SearchVolume`, `OreScanner`, `OreTargetFailures`, the old ephemeral `MiningSession`) was deleted outright rather than extended. This section describes what replaced it: a **Work Site Marker** foundation, shared across every future Work job, not Mining-specific — Mining's real digging logic is a later stage built on top of it.

**The marker itself is a vanilla `Sign`** — no new `Block`/`Item` registration. What makes a placed sign "one of ours" is a NeoForge data attachment, not a custom block type: `attachment/ModAttachmentTypes.WORK_SITE_MARKER` (registered via `DeferredRegister<AttachmentType<?>>` against `NeoForgeRegistries.Keys.ATTACHMENT_TYPES`, the exact `DeferredRegister` shape `ModEntityTypes` already uses for entity types) holds an `attachment/WorkSiteMarkerData` record on the placed `SignBlockEntity`, persisted via `AttachmentType.Builder.serialize(Codec)` — this mod's first use of a real Mojang `Codec` rather than hand-rolled string encode/decode. `WorkSiteMarkerData` carries the owning `WorkJob`, a `MiningRules` record (`MiningStrategy` — `STRIP`/`BRANCH`/`QUARRY`/`CAVING` — plus bore width/height/max distance; only Strip's fields do anything yet, the others are reserved shape for later stages), and `Map<UUID, Bookmark>` — one resume-progress entry **per linked companion**, not one shared position, since two companions working the same site should be doing different parts of it, not racing for the same block. `Bookmark` started as an empty placeholder record (`Codec.unit(EMPTY)`) and grew its first real field — `advanced: int`, Strip's blocks-cleared-so-far counter — once Strip Mining below needed somewhere to persist progress. One real bug caught during this work: `Codec.unboundedMap` needs its key codec to serialize as a string, so the bookmark map's `UUID` keys must use `UUIDUtil.STRING_CODEC`, not `UUIDUtil.CODEC` (which encodes as an int array) — using the wrong one compiles fine but silently fails to persist the whole attachment to disk, caught only by a GameTest that round-trips the codec through `NbtOps`, not by any in-memory assertion.

**Companion side**: `CompanionEntity` tracks which marker it's currently pointed at per job — `getWorkSiteMarkerPos(WorkJob)`/`getWorkSiteMarkerDimension(WorkJob)`/`setWorkSiteMarker(...)`/`clearWorkSiteMarker(...)`, dispatched through the same nullable-accessor `switch` pattern as `getWorkJobWhitelist`/`getWorkJobBlacklist` (`workSiteMarkerPosAccessor` returns `null` for any job without a slot — today only `MINING` has one; other jobs get their own `DATA_` field added when they need it, not pre-built speculatively). Position is synced `SynchedEntityData` (the GUI shows it); dimension is a plain, non-synced field persisted only through NBT, mirroring exactly how `homeDimension` is handled alongside the synced `DATA_HOME_POS`. `attachment/WorkSiteMarkerLookup.resolve(companion, job)` is the read path everything else uses: present pointer → same dimension → `level.isAreaLoaded(pos, 0)` → `SignBlockEntity` → attachment present and job matches, `Optional.empty()` on any failure, matching `HomePositioning`'s Optional-on-failure shape and the standing chunk-ticket-leak constraint (never force-loads).

**Creation flow** (Work tab, Mining card, "Get Marker"): `StartWorkMarkerCreationPayload` arms a `PendingAssignmentState` entry — the existing `HOME`/`CHEST` shift-click-assignment machinery, widened with two new `AssignmentType` values (`WORK_MARKER_CREATE`, `WORK_MARKER_LINK`) and an added `@Nullable WorkJob job` field on the `PendingAssignment` record (backward-compatible via a 5-arg `begin(...)` overload for the existing Home/Chest call sites) — and gives the player one `Items.OAK_SIGN`, dropped at their feet if their inventory is full. `homebase/WorkSiteMarkerListener` reacts to `BlockEvent.EntityPlaceEvent`: if the placer has an active, unexpired `WORK_MARKER_CREATE` assignment and just placed a `Sign`, it hands off to `attachment/WorkSiteMarkers.assign(...)`.

**Linking flow** ("Link Existing Marker"): same pending-assignment shape but `WORK_MARKER_LINK`, completed through `homebase/BlockAssignmentListener`'s existing shift-right-click branch (now three types instead of two) — validated against an *existing* marker's stored job before calling the same `WorkSiteMarkers.assign(...)`.

**`WorkSiteMarkers.assign(level, sign, pos, job, companion)`** is the one operation both flows funnel into: if the sign has no existing marker data, create fresh (`WorkSiteMarkerData.create`); if it already has data, just add the companion to the bookmark map (`withCompanion`) — creation and linking are the same underlying write, just reached with different validation. Either way it detaches the companion from whatever marker it was previously pointed at for that job first (best-effort — skipped if that chunk isn't loaded; a stale companion UUID left in an orphaned marker's bookmark map is harmless and ignored by every reader), satisfying "placing a new one replaces the old."

**Rule-editing GUI**: right-clicking an existing marker sign without shift and with no pending assignment cancels vanilla's sign-text-edit screen (`BlockAssignmentListener.tryOpenWorkSiteMarkerEditor`, same cancel-before-vanilla-handles-it idiom the rest of this class already uses) and sends `OpenWorkSiteMarkerPayload` to just that player. The client opens `client/gui/WorkSiteMarkerScreen` — plain vanilla `Button`s cycling through options rather than `CompanionScreen`'s fancier `FieldRow`/`StepSlider` widgets, a deliberate simplification since this screen only exposes Strip's three fields for now and isn't worth the same polish investment until Branch/Quarry/Caving give it more to show. Edits send `SetWorkSiteMarkerRulesPayload` back; the server re-resolves the sign at that position and requires the sender to own at least one companion currently linked in its bookmark map before applying the change.

**Home Safe Zone and the refined-block blacklist** (`ai/work/WorldSafety`) are deliberately not marker-specific — every future world-modifying job needs both, so they're built once as shared, independently unit-tested checks, not wired into any digging yet (there is none). `isWithinHomeSafeZone` reuses the companion's existing `getHomePos()`/`getHomeRadius()` rather than introducing a second radius setting, per Peter's choice. `isRefinedBlock` checks the target block's item form against vanilla `ItemTags` (`PLANKS`, `WOOL`, `TERRACOTTA`, `STAIRS`, `SLABS`, `WALLS`) plus NeoForge's `c:bricks`/`c:concretes`/`c:glass_blocks`/`c:glass_panes` common tags — a tag-driven filter in the same style as `CompanionScreen.ItemCategory`'s `c:ores`/`c:crops`/`c:foods`, so a future job never needs to enumerate "polished_diorite, cut_sandstone, ..." by hand.

### Strip Mining: the first real digging behavior

`ai/work/mining/MiningJobBehavior` went from a marker-gating stub to real Strip Mining on top of the foundation above (Branch/Quarry/Caving are still stubs — `MiningRules.strategy` is read but not yet branched on). `isDomainReady()` grew two more checks beyond "does a marker exist": `GameRules.RULE_MOBGRIEFING` must be on (this mod's block-breaking/placing gate), and the tunnel must not be exhausted (`StripTunnel.isExhausted(rules, bookmark.advanced())` — once `advanced >= maxDistance`, the site is done for this companion until the marker's rules or bookmark change).

**No new per-companion session state was needed for the digging itself** — a deliberate simplification over the deleted first attempt's `MiningSession`. Since the tunnel is carved by the companion one block at a time, everything already-cleared stays clear, so "which block comes next" is always a pure function of `Bookmark.advanced` (the one real field the once-empty placeholder record grew) plus a fresh, cheap re-scan of the current cross-section each tick — nothing about phase/target/failures needs to persist between ticks. The one thing that *does* need small per-companion memory — the Job Timer's session-start tick and post-expiry yield window, since that belongs to the companion+job pair, not the site — lives in a small `WeakHashMap<CompanionEntity, JobTimerState>` on the behavior instance, same leak-safety shape as everything else in this codebase that needs per-entity working memory.

**Tunnel geometry** (`ai/work/mining/StripTunnel`, a pure, side-effect-free helper): origin is the marker sign's position advanced one block in its facing direction. Facing is read live from the sign's `BlockState` every tick, not cached — it branches on placement style, since a wall sign (`WallSignBlock.FACING`, a plain `DirectionProperty`) and a standing sign (`StandingSignBlock.ROTATION`, a 16-step `IntegerProperty` converted via `RotationSegment.convertToDegrees` then `Direction.fromYRot`) expose their orientation completely differently. `crossSection(origin, facing, rules, advanced)` returns the `boreWidth × boreHeight` list of cells for one row, centered on the perpendicular axis (`facing.getClockWise()`).

**Per-tick cell resolution** (`MiningJobBehavior.classify`/`act`) walks the current cross-section in a fixed order and takes exactly one meaningful action per tick — trivially-resolved cells (already air, or resolved-without-breaking below) are skipped for free within the same tick, so most ticks do real work, not busywork:

1. Air → resolved.
2. `WorldSafety.isWithinHomeSafeZone` or `isRefinedBlock` → resolved *without breaking*, permanently — the tunnel gets a gap there rather than the companion ever touching a player's stuff.
3. `BlockState.getDestroySpeed(level, pos) < 0` (bedrock and similar) → resolved without breaking.
4. On the whitelist (`getWorkJobWhitelist(WorkJob.MINING)`, not blacklisted) and no equippable pickaxe can harvest it (`CompanionEntity.tryEquipPickaxe` returns false) → resolved without breaking, left for the player — not a stall, and not retried.
5. Too far to interact → path/move toward it, retried next tick.
6. Lava on any of the 6 neighbors (`FluidTags.LAVA`) → plug it with one cobblestone from cargo if carrying any (`level.setBlockAndUpdate`, gated by the same mobGriefing check `isDomainReady()` already made); no cobblestone → resolved without breaking. Scope note: only lava is checked this pass, not water or falling gravel/sand — a reasonable place to extend later, not attempted here.
7. Whitelisted ore with a usable pickaxe → `companion.tryEquipPickaxe` (searches the *full* 36-slot cargo, not just the hotbar the way `trySwapToWeaponOfCategory` does for combat weapons, since a player should be able to hand over a pickaxe through any cargo slot; ranks multiple candidates by `ItemStack.getDestroySpeed`) → `companion.swing(InteractionHand.MAIN_HAND)` → `Block.getDrops` (tool-aware, same call already used in loot resolution elsewhere) → `level.destroyBlock(pos, false, companion)` → insert drops into cargo, overflow dropped in the world.
8. Everything else (filler — stone, deepslate, dirt, ...) → swing, `destroyBlock`, no drop computation, nothing collected — matches "filler... not collected as a goal."

Once every cell in a row resolves, `Bookmark.advanced` increments and saves via `WorkSiteMarkerLookup.Handle.save(...)`, and every 8 rows (`advanced % 8 == 0`) the tunnel floor position is checked with `Level.getMaxLocalRawBrightness` — below the vanilla mob-spawn-safe threshold (8) and carrying a torch places one there. No ladder placement this stage; that's Quarry-specific per the original design and out of scope until Quarry exists.

**Job Timer and deposit** are unchanged from the deleted first attempt's design, since neither depends on how digging itself works: `WorkJobSettings.sliderIndices()[1]` still indexes the same `{5,10,15,30}`-minute steps (a per-job GUI setting, untouched by the marker split), and once elapsed exceeds it the companion yields to the next priority job for a comparable duration. Cargo full triggers the same path-to-`AssignedStorage.resolveChest`-then-`depositAll` flow built and tested in the marker-foundation stage.

**Debug commands**: `/dropzone debugwork start|next <companion>` (see "Debug behavior" below) exist specifically to make testing this without waiting on the real throttle/timer practical.

### Vein following

Peter clarified the whitelist's real purpose after Strip Mining shipped: the whitelist isn't only "what's worth breaking inside the tunnel's own cross-section" — it also means "if the companion comes across one of these while mining, clear the whole connected vein," including ore sitting outside the bore's normal footprint. `classify`'s `NEEDS_BREAK_ORE` case now calls `MiningJobBehavior.breakOreAndDiscoverVein` instead of breaking the cell and moving on: it breaks the trigger block exactly as before, then floods outward from it (`findConnectedVein`, 6-directional, same `Item` as the trigger — whitelist/blacklist status is identical for every block of one item, so the flood-fill never re-checks either set, only `WorldSafety`) and queues whatever it finds.

The queue is a small per-companion `Deque<BlockPos>` (`veins`, `WeakHashMap<CompanionEntity, Deque<BlockPos>>` — the same leak-safety shape as `jobTimers`, evicted automatically when the companion is GC'd). `tick()` checks it right after the cargo-full/deposit check and before the tunnel row loop: a non-empty queue means `tickVein` drains exactly one position that tick — travel if too far, plug if lava-adjacent, otherwise equip/swing/break/collect via the same `breakOre` the tunnel itself uses — and returns, taking priority over tunnel progress until the vein empties. Cargo-full is still checked first every tick, so a vein that fills cargo partway through correctly breaks off to deposit and resumes the remaining queued positions afterward. The queue is bounded by `MAX_VEIN_SIZE = 32` (a one-time, bounded cost per discovery — at most `32 × 6` loaded-chunk reads, not a recurring scan) and every candidate is guarded by `level.isAreaLoaded(pos, 0)` before being touched, matching every other world scan in this codebase. It is **not** cleared in `stop()`, matching the tunnel bookmark and Job Timer's "don't wipe progress on a combat interruption" rule.

Two GameTest bugs surfaced while writing this stage's coverage, both worth recording since neither was a production-code defect:

- A vein-following test asserted `Bookmark.advanced` after a fixed tick count, run a couple of ticks past the minimum actually needed. With a 1×1 cross-section, once the vein detour finishes, every following tick that finds an already-air single-cell row advances the bookmark instantly — so "a few extra ticks for safety margin" silently over-advances into rows that were never really mined. Same failure shape as an earlier Strip Mining test bug (see git history); the fix both times was retracing the exact tick sequence and using the precise minimum, not padding it.
- A `MAX_VEIN_SIZE`-cap test filled every position within the companion's interact-range sphere with ore to exercise the cap, but the sphere overlapped the marker sign's *own support block*. Filling it with ore was harmless at setup time, but breaking it mid-vein knocked the standing sign down — same as it would for a player mining under one — and every subsequent tick's marker lookup came back empty, silently halting all further progress. The fix excludes both the marker position and its support block from the test's fill area; nothing in production code needed to change, since a companion breaking out from under its own marker in real play is a real hazard worth knowing about, not a bug to code around here.

## Rendering and local skins

The renderer selects a classic or slim vanilla player model and matching armor layer. Armor hiding temporarily makes selected armor slots appear empty only during the renderer's `try/finally`-bounded render call, preserving gameplay equipment. Hand items are suppressed while sleeping.

Local skins are read from `<game directory>/dropzone/skins/classic` and `slim`. Filenames are lowercased and every invalid resource-path character becomes `_`; the resulting ID is `<variant>/<sanitized-stem>`. Empty sanitized names are skipped. The display name remains the original filename stem.

Client renderer setup performs the initial scan before any world renders a companion, so a persisted ID resolves without opening Customize after reload or reconnect. Opening Customize scans at most once again per screen, while Refresh rescans and re-registers every active texture so changed pixels appear immediately. Files are sorted case-insensitively with a natural tie-breaker; the first sanitized ID wins and later collisions are logged and skipped. Deleted IDs release their texture registrations. I/O and runtime decoding failures are logged and skipped. Missing selected IDs fall back to classic Steve without changing the entity's stored selection, so restoring the asset and refreshing makes it usable again.

Skin IDs, not PNG bytes, are synced and persisted. Every multiplayer client must have the same local files to see the same appearance.

## Payload and authority contracts

The payload protocol version is `"1"`. Twenty-six server-bound payloads cover mode, stance, profile, inventory opening, two assignment starts, home radius, home duty, dismissal, release, armor visibility, lantern preference, skin, name, tether, Wander radius, the seven Work-tab mutations (job enabled, all-jobs-enabled, job order, job field, job slider, job task toggle, job item add/remove), and the three Work Site Marker flows (start creation, start linking, set marker rules). Three client-bound payloads carry a bounded debug path snapshot, cache-clear scope, and the marker rule-editor's open request.

Every server mutation handler resolves the entity ID from the sending player's current level and requires ownership. Inventory opening additionally requires the same interaction-reach predicate as the menu's ongoing validity check. Home and Wander radii are clamped again by entity setters. Name and skin codecs cap encoded strings at 32 and 64 characters respectively; the name handler trims and caps again, and the skin setter enforces its cap for both payload and NBT input.

[NeoForge invokes registered payload handlers on the main game thread by default](https://docs.neoforged.net/docs/networking/payload/) because registration never selects the network thread. A `ConcurrentHashMap` is therefore not required for pending assignments under the current registration.

Client-only setup is split by responsibility. `DropzoneClientSetup` is `Dist.CLIENT`-restricted and handles renderer, menu-screen, and debug-sink registration events. `DropzoneClient` handles client interaction and render events. The loader routes each subscriber method to the event bus appropriate for its event type. Common entity interaction returns success without referencing a client screen class.

## Debug behavior

`/dropzone debugcombat` and `/dropzone debugpath` require permission level 2 and reset on restart. Combat debug is a process-wide boolean and logs target changes, sensor decisions, healing phases, retreat, kiting, and attacks. Path debug is scoped to the invoking player's UUID and publishes current path and jump state only to that enabled, authorized player when the companion is tracked. Permission loss revokes it automatically. The Home Radius overlay is a separate client-local toggle keyed by runtime entity ID and is not persisted.

`/dropzone debugwork start <companion>` and `/dropzone debugwork next <companion>` (permission level 2, take an entity selector resolving to a `CompanionEntity`) drive `CompanionWorkGoal` directly rather than waiting on its normal 40-tick evaluation cadence. `start` calls `TickThrottle.forceReady()` so the goal's next `canUse()` check happens immediately instead of waiting up to two seconds. `next` stops whatever job is currently active (or, if none is active, whatever job the scheduler would pick next) and marks it as debug-skipped for 10 seconds — `WorkJobScheduler`'s enabled-predicate and `canContinueToUse()` both consult this via `CompanionWorkGoal.isDebugSkipped`, so the very next evaluation is forced onto the following eligible job in priority order without touching the player's actual enabled-flag settings. The skip is time-bounded and per-goal-instance (no new persisted or global state), so it can't leak or survive past the companion despawning. Neither command bypasses mode-gating (below) — forcing the throttle doesn't help if the companion isn't in Home mode.

**Work jobs only run in Home mode.** This surfaced from Peter's first live playtest of Mining: with a marker placed and the job enabled, the companion still just wandered instead of walking to the tunnel. `CompanionWorkGoal` was registered by Foundation at priority 10, one slot below `CompanionHomeWanderGoal`'s 9, with no relationship to `CompanionMode` at all — reasonable on paper, but nothing exercised it end-to-end until a real `WorkJobBehavior` existed, so the gap was never caught until this session's live test. In practice every mode had a same-flag (`MOVE`/`LOOK`) goal that outranked it: Follow (priority 5) whenever the player was more than a few blocks away, Wander (7) on its own random-stroll cadence, Home Wander (9) the same way — and Stay would have been worse, not better, since `setMode(STAY)` drives vanilla's `setOrderedToSit(true)` and stops the companion moving at all. Asked how Work should relate to the existing modes, Peter's call: Work is now exclusively a Home-mode behavior. `CompanionWorkGoal.canUse()`/`canContinueToUse()` both require `companion.getMode() == CompanionMode.HOME` (same idiom the other mode-gated goals already use), and the goal moved to priority 9 — one slot *above* Home Wander (now 10) — so an eligible job wins the flag conflict and interrupts an idle wander stroll, and cleanly loses the slot back once nothing is eligible. `companionWorkGoalOnlyRunsInHomeMode` (GameTest) locks this in: Follow/Stay/Wander all report `canUse() == false` even with an eligible marker and enabled job, Home reports `true`.

Debug facilities are diagnostics, not test coverage.
