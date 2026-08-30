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
- restores the default home radius, work radius, breaks-enabled flag, break duration, and Job Timer, clears any in-progress break countdown, disables every home duty, and disables every Work job (reset to the default priority order);
- selects Wander mode at the release position;
- leaves name, skin, armor visibility, lantern preference, combat stance/profile, tether distance, wander radius, per-job settings and item whitelist/blacklist selections, equipment, and carried inventory intact.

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
| Work radius | 16 through 128 | 48. Setter clamps on the entity. Applied instead of Home radius while `CompanionJobGoal` has an active job; see "Why job dispatch is one shared Goal". |
| Breaks enabled | boolean | true. Disabling skips the entire between-job break/deposit routine; a finished job is immediately followed by the next one. |
| Break duration | 30s through 3min, 30s steps | 90s (1800 ticks). Setter clamps then snaps to the nearest 30s step on the entity. |
| Job Timer | 5, 10, 15, or 30 min | 15 min (18000 ticks). One shared value for every job, not per-category; setter snaps to the nearest of the four values. |
| Wander radius | 8 through 64 | 24. Setter clamps on the entity. |
| Home duties | Defend Home, Crop Farming, Animal Gathering | All false. Only Defend Home has runtime behavior; Crop Farming and Animal Gathering keep their `HomeDuty` values and NBT for save compatibility but are no longer shown in the Home Base card's duty list, since Farming and Husbandry moved to the Work tab. |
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
| `WorkRadius` | integer | 48; loaded values are clamped to 16-128 |
| `BreaksEnabled` | boolean | true |
| `BreakDurationTicks` | integer | 1800; loaded values are clamped to 600-3600 and snapped to the nearest 600-tick (30s) step |
| `JobTimerTicks` | integer | 18000; loaded values are snapped to the nearest of 6000/12000/18000/36000 |
| `WanderRadius` | integer | 24; loaded values are clamped to 8-64 |
| `DefendHome`, `CropFarming`, `AnimalGathering` | booleans | false |
| `CompanionInventory` | container tag | empty 36-slot inventory |

`homeDimension` and the Wander anchor are server-only. The Wander anchor is not saved separately; restoring `Mode=WANDER`, including the missing-key compatibility default, calls `setMode` and captures the loaded entity position. Dismissal requests, well-fed timers, consumption phases, goal timers, path execution state, jump failure memory, Mining's current target/approach-tick/failed-target memory (`CompanionMiningState`), and pending block assignments are transient. Skin IDs are capped to 64 characters both for network mutations and NBT loads.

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

Home movement uses vanilla `Mob.restrictTo` with the stored home and radius. The restriction is a three-dimensional sphere. Both the Home Radius and Work Radius overlays are only a horizontal client rendering.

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

The Work nav item and its per-category card are real, entity-backed settings, not a mock. `WorkCategoryDef` (job, label, icon, one field, up to three sliders, task-toggle labels, item chip groups) is a fixed table for all seven `WorkJob` values (Mining, Fishing, Farming, Husbandry, Wood Cutting, Cooking, Crafting) and only supplies presentation metadata; every mutable value it describes now lives on `CompanionEntity`. `WorkCategoryState` is rebuilt fresh from the entity each time the active category's card is built (`new WorkCategoryState(companion, def)`) — it is a read-only snapshot for rendering, never the source of truth. `CompanionScreen.buildWorkJobList()` reads `companion.getWorkJobOrder()` directly instead of holding its own list, and `selectedWorkJob` (a plain `WorkJob` field, deliberately not named `activeWorkJob` — that name was tried once and confused during manual validation with the server-authoritative running job) is the only piece of screen-local, non-persisted Work-tab state — which category's card is currently open, matching how `activeTab` itself is never persisted. Nothing about a job's real runtime status (whether `CompanionJobGoal` is actually running it right now) is read from `selectedWorkJob` or any other client-optimistic field.

`CompanionEntity` stores, per `WorkJob`: an enabled flag (one `Boolean` `SynchedEntityData` field per job, dispatched through `isJobEnabled`/`setJobEnabled` — an exhaustive `switch`, the same shape as `isDutyEnabled`/`setDutyEnabled`), the priority order (one comma-joined `String` of `WorkJob` names, parsed via `WorkJob.valueOf` with a decode-failure fallback to `List.of(WorkJob.values())`, the same forward/backward-compatible convention `TetherDistance` already uses), and per-job settings (one compact `String` field per job decoded through `WorkJobSettings`, a `record(int fieldIndex, int[] sliderIndices, boolean[] taskToggles)` with a semicolon/comma-delimited `encode()`/`decode()` pair that falls back to `WorkJobSettings.EMPTY` on any malformed or wrong-part-count input rather than throwing). Item whitelist/blacklist sets are one `String` field per list a job actually has — Mining/Farming/Wood Cutting get both, Cooking/Crafting get whitelist-only, Fishing/Husbandry get neither — comma-joined `ResourceLocation` strings decoded to `Set<ResourceLocation>`; `workJobWhitelistAccessor`/`workJobBlacklistAccessor` return `null` for a job/list combination that doesn't apply, and every getter/setter checks that before touching `SynchedEntityData`. `WorkJobSettings` arrays are not content-compared by the generated record `equals()` — anything that needs to compare two instances (tests included) must compare `fieldIndex()` and use `Arrays.equals` on the two array components individually, not rely on `WorkJobSettings.equals()`.

Item chip groups are not hardcoded strings: `WorkChipGroupDef` carries an `ItemCategory` enum whose `candidates()` scans `BuiltInRegistries.ITEM` against a `Predicate<Item>` — a NeoForge convention tag (`c:ores`, `c:crops`, `c:foods`), the vanilla `ItemTags.LOGS` tag, or `item -> true` for Crafting's full-registry pool — so modded items appear automatically without any mod-specific code. Selections are stored as `ResourceLocation` (registry id), not `Item` references. Picking an item replaces the category card with a searchable `ItemCandidateGrid` (already-selected items excluded) via `CompanionScreen.itemPicker`; Cancel or a pick both return to the normal card, and a pick/removal sends `SetWorkJobItemPayload` (job, blacklist flag, item id, added/removed) before applying the optimistic local update.

Every `FieldRow` (Mode/Stance/Profile in Behavior, and each Work category's own field) opens a full-option list via `CompanionScreen.fieldPicker`, replacing the card content the same way the item picker does, rather than cycling through options on repeated clicks.

Dragging a `WorkJobRow` by press-drag-release reorders `companion.getWorkJobOrder()` and sends `SetWorkJobOrderPayload` on release; while dragging, `CompanionScreen.renderWorkDragOverlay` draws a floating ghost of the row following the cursor and an insertion line at the computed drop index, reading live mouse position each frame rather than driving the drag through `mouseDragged`. Enable All/Disable All below the job list send a single `SetAllWorkJobsEnabledPayload` that flips all seven jobs in one round trip rather than one payload per row.

#### Why job dispatch is one shared `Goal`, not one per job

The player can reorder the job-priority list live, but vanilla `GoalSelector` priorities are plain integers assigned once in `registerGoals()` — they cannot be reassigned per-tick to track a live reorder, and `GoalSelector` has no re-registration API. Registering one `Goal` per job at a priority reflecting its list position (the naive approach) would require re-registering goals on every drag, which isn't supported.

The resolution: every future job behavior shares one vanilla priority slot (10, directly below Home Wander's 9 — purely additive) and one real `Goal`, `ai/work/CompanionJobGoal`. That goal does not know how to mine or farm; it holds a reference to a small static `ai/work/WorkJobBehaviorRegistry` (`EnumMap<WorkJob, WorkJobBehavior>`, fixed at 7 entries, populated once at class-init by each job's own static registration call — the same risk profile as `ModEntityTypes`'s `DeferredRegister`, not a per-entity or per-tick-growing structure) and, on a throttled interval, asks the pure function `ai/work/WorkJobScheduler.selectEligibleJob(order, enabled, domainReady)` which registered, enabled job — walked in the player's live priority order — is both enabled and `WorkJobBehavior.isActive()`. `WorkJobBehavior` is the arbitrator's per-job contract: `isActive(CompanionEntity)`, `onGainControl(CompanionEntity)`, `tick(CompanionEntity)`, and `onLoseControl(CompanionEntity, ControlLossReason)`, plus a no-op-default `debugReset(CompanionEntity)` for later diagnostics — a small "Process" shape (one active check, one gain/tick/lose lifecycle) rather than a full state machine, deliberately mirroring the "one goal, many candidate processes, priority arbitration" idea used by pathing-bot process managers generally and reimplemented here in this project's own conventions and naming.

`ControlLossReason` (`INTERRUPTED` or `RELEASED`) answers a question `Goal.stop()` itself cannot: was this job voluntarily done with control, or did something else force it out? Vanilla's `Goal` API calls `stop()` identically either way, so `CompanionJobGoal` infers the answer itself: if the job would still pass its own `canContinueToUse()` check (still `CompanionMode.HOME`, its behavior still `isActive()`) at the moment `stop()` fires, nothing about the job itself changed — a higher-priority vanilla goal (combat, healing, retreat) must have taken the `MOVE`/`LOOK` flags away, so the reason is `INTERRUPTED`. Otherwise the job's own state changed (mode left Home, or it decided it has nothing left to do) and the reason is `RELEASED`. A `WorkJobBehavior` that cares about resuming cleanly (for example, walking back to the same target instead of picking a new one) can key off `INTERRUPTED` to keep its in-memory state instead of clearing it; one that doesn't care can treat both reasons identically. This does not attempt Baritone's `isTemporary()`/`onLostControl()` distinction between Work jobs preempting each other, since `CompanionJobGoal` does not currently re-arbitrate away from a running job while it stays active — only external preemption produces `INTERRUPTED` today. `CompanionJobGoal` only ever calls the currently-selected job's methods; `canUse()`/`canContinueToUse()` additionally require `CompanionMode.HOME`, matching every other home-life goal. Each future per-job issue implements `WorkJobBehavior` and registers itself; none of them ever touch `registerGoals()` or vanilla priorities again. `WorkJobScheduler` takes no Minecraft types beyond `WorkJob` itself, so it is covered by plain JUnit 5 tests (`WorkJobSchedulerTest`) using fake predicates rather than a running game.

Foundation shipped with `WorkJobBehaviorRegistry` empty, so `CompanionJobGoal.canUse()` correctly always returned false — the goal was real, wired at priority 10, and evaluated on a schedule, but nothing ran. `Dropzone`'s constructor now registers the first real entry, `WorkJobBehaviorRegistry.register(WorkJob.MINING, new MiningJobBehavior())`, alongside the other one-time deferred-register calls; every other `WorkJob` is still unregistered, so `WorkJobBehaviorRegistry.get(job)` returning `null` for those remains the normal, expected state until each one's own issue lands. `CompanionEntity.release()` walks every registered behavior and calls `debugReset(this)` so releasing a companion also clears any in-progress job-specific state (Mining's current target and failed-target memory) alongside every other Work-tab field it already resets.

`ai/work/TickThrottle` (a `lastTick` field plus `ready(now, intervalTicks)`) centralizes the `lastCheckTick`/`level().getGameTime()` throttling idiom already hand-rolled by `CompanionLanternGoal` (20 ticks), `CompanionTargetReachabilityGoal` (20-tick cooldown), and `CompanionPathNavigation`'s debug-packet throttle (5 ticks). `CompanionJobGoal` constructs its `TickThrottle` with `companion.getId() % 40` as the initial offset and evaluates every 40 ticks (2 seconds), so many companions' evaluations land on different ticks instead of all spiking together. Every future job behavior that needs its own "don't rescan the world every tick" gate should reuse `TickThrottle` rather than hand-rolling another `lastCheck` field. Foundation itself does no world scanning — there is no job behavior yet to scan for anything — so it force-loads no chunks; this is documented here as a standing constraint for every future job behavior: read only already-loaded/ticking chunks, never force-load one just to check it.

#### Work Radius

A job needs to range farther from home than the idle-life safe zone Home Radius represents, but `CompanionJobGoal` still requires `CompanionMode.HOME` like every other home-life goal, so the two radii cannot simply be the same value. `CompanionEntity` tracks a transient, non-synced `workJobRunning` flag, flipped by `CompanionJobGoal.start()`/`stop()` via the public `setWorkJobRunning(boolean)`. `syncMovementRestriction()` (called every server tick from `aiStep()`) uses Work Radius instead of Home Radius while that flag is set, and reverts to Home Radius the instant the goal stops — including when a higher-priority goal preempts it, since `Goal.stop()` still runs on preemption. This directly resolves an earlier defect where treating Home Radius as both the idle safe zone and the job's travel boundary could strand a job outside interaction range of its own target: Work Radius (16-128, default 48) is sized independently and is normally set larger than Home Radius.

#### Job Timer is a scheduler time slice, never a cooldown

The Work tab's "Job Timer" slider (5/10/15/30 minutes, stored as `CompanionEntity.getJobTimerTicks()`/`setJobTimerTicks()`, the setter snapping to the nearest of those four values rather than clamping a continuous range) is one global setting shared by every job, not a per-category one - a job's time slice means the same thing regardless of which job is running, so there was no reason for seven independent copies of the same slider. It lives in the Work tab's shared controls area alongside Work Radius and the break controls, not on any per-category card. It is settings data only as of Foundation - no `WorkJobBehavior` reads it yet. Its intended contract, binding on every future job that does consume it: expiring a Job Timer slice must trigger the scheduler's next evaluation, never impose an equal-length forced-idle period. A `WorkJobBehavior` whose slice has ended should simply report `isActive() == false` for that reason; if `CompanionJobGoal` then finds no other enabled+ready job in priority order, `canUse()` naturally returns false and the same job's own `isActive()` is asked again on the very next evaluation with no scheduler-imposed wait in between. Genuine blockers — combat, healing, sleep, a full cargo hold, missing tools, unsafe world state — must pause work through their own explicit reason inside that job's `isActive()`, never by inventing an artificial cooldown to preserve some other invariant. `CompanionJobGoal` itself never remembers "this job just finished, wait before offering it again"; the only throttling in Foundation is the shared 40-tick evaluation cadence, which applies uniformly regardless of which job last ran.

#### Between-job breaks

When a job stops with `ControlLossReason.RELEASED` (it genuinely finished, not `INTERRUPTED` by something external), `CompanionJobGoal` checks `CompanionEntity.isBreaksEnabled()`. If breaks are on, it calls `CompanionBreakController.startBreak`, which sets `breakEndsAtTick` to now plus `getBreakDurationTicks()`; if breaks are off, arbitration proceeds straight to the next job with no pause, exactly like before this feature existed. `CompanionEntity.isOnBreak()` is just `breakEndsAtTick > level().getGameTime()`, true on both logical sides since client and server game time stay in sync.

A break is not its own `WorkJobBehavior` and never touches `WorkJobBehaviorRegistry` - it is not a player-selectable job, so it is handled entirely inside `CompanionJobGoal` itself as a second small state alongside `activeJob`. While `isOnBreak()` is true, `canUse()`/`canContinueToUse()` skip the normal scheduler branch entirely; whether they return true depends on `CompanionBreakController.canAttemptDeposit` (cargo actually holds something in the cargo range, indices `CompanionEntity.HOTBAR_SIZE` and up, and `AssignedStorage.resolveChest` resolves a real container) and a per-goal-instance `depositAttemptedThisBreak` flag that guarantees at most one deposit attempt per break. When neither condition holds - no chest assigned, cargo already empty, or the one attempt already happened - `CompanionJobGoal` simply declines control for the rest of the break window, and whatever idle behavior would otherwise run (typically `CompanionHomeWanderGoal`, one priority level above Work) takes over on its own; this is what makes the "wander around while on break" half free. When a deposit is warranted, `start()` issues one `getNavigation().moveTo` toward the stored chest position, and `tick()` calls `CompanionBreakController.tickDepositTrip` every subsequent tick, which deposits and reports done once the companion is within 2 blocks of the chest, or gives up and reports done after 600 ticks (30s) of failing to arrive - either outcome sets `depositAttemptedThisBreak`, ending the sub-goal's `canContinueToUse()` on the next check. The whole deposit-and-wander sequence shares the single break timer set at the start; a long walk home simply leaves less time to wander afterward rather than extending the break.

`ai/work/CompanionBreakController` only orchestrates the trip; the actual item transfer is `homebase/AssignedStorage`, a small general-purpose helper (`resolveChest`, `insert`, `depositCargo`, `hasCargoToDeposit`) kept in `homebase/` alongside the other home/storage-position code rather than in `ai/work/`, since "move items into the assigned chest, if any" is not itself a scheduling concern. `resolveChest` requires the stored position, a matching stored home dimension, an already-loaded chunk (never force-loaded, the same standing constraint as everywhere else in Work), and a live `Container` block entity at that position - a torn-down chest or one in an unloaded chunk is treated identically to "no chest assigned," which is exactly the "hold onto what it has and just wander" fallback. `depositCargo` only iterates cargo indices (`CompanionEntity.HOTBAR_SIZE` and up); hotbar tools/weapons/food are never touched. `insert` fills matching partial stacks before using empty slots and returns whatever did not fit, so a full or nearly-full chest simply leaves the remainder in cargo rather than losing it.

Interrupting a break (mode leaves Home, or a higher-priority vanilla goal preempts the deposit sub-goal mid-walk) does not cancel or reset `breakEndsAtTick` - it is a plain game-time value, so an interruption just quietly eats into the remaining break time rather than requiring its own recovery logic, the same trade-off Foundation already makes for Job Timer accounting.

#### Mining: Scout (#31)

`WorkJob.MINING` dispatches on the persisted `MiningTask` (`entity/MiningTask`, ordered `SCOUT, TUNNEL, BRANCH, SPELUNK, QUARRY` to match the milestone build order so future dropdown appends never renumber an existing option's index) rather than exposing one `WorkJobBehavior` per task; only `SCOUT` does anything today; `ai/mining/CompanionMiningController.isActive` returns `false` immediately for every other `MiningTask` value. Mining's Work-tab field option list is `["Scout"]` only - Tunnel/Branch/Spelunk/Quarry are added one label at a time as #32-#35 ship, following raygoe's Foundation-review lesson against exposing a control for behavior that does not exist yet. Because the field's option count can shrink between versions (it did, from three placeholder strings down to one real one), `CompanionScreen.WorkCategoryState`'s constructor clamps a persisted `fieldIndex` into `[0, optionLabels().size() - 1]` before use, so a stale save from an older build can never index past the end of a since-shrunk list.

`MiningJobBehavior` is the one instance registered into `WorkJobBehaviorRegistry` for every companion, so it cannot hold per-companion fields itself - any mutable Scout state lives on `CompanionEntity.getMiningState()` instead (a `CompanionMiningState`: the current target `BlockPos`, an approach-tick counter, and a `FailedTargetTracker`), the same reasoning that already puts `JumpFailureTracker` on the per-entity `CompanionPathNavigation` rather than on a shared navigation class. `FailedTargetTracker` is `ai/pathfinding/ExpiringDirectedEdgeSet`'s shape adapted for single positions instead of directed edges (a `Map<Long, Long>` of `BlockPos.asLong()` to an expiry timestamp, 15-second lifetime): a block the companion failed to reach or mine is skipped for the rest of that window so a single unreachable ore does not repeatedly win the "nearest candidate" scan.

`isActive(companion)` gates on `MiningTask.SCOUT`, a `ServerLevel`, and `GameRules.RULE_MOBGRIEFING` (a companion autonomously breaking blocks is exactly the kind of world alteration a server owner turning that rule off is trying to stop, the same reasoning applies to every future Mining task) before either re-validating the existing target or calling `findTarget`. `findTarget` walks growing Chebyshev-distance rings (a fixed `SEARCH_HEIGHT_SPAN` of 8 blocks above/below the companion at every ring cell) out to the Search Radius setting, skipping any position outside the standing Work Radius from home, any position in `FailedTargetTracker`, and any unloaded chunk (`Level.isAreaLoaded(pos, 0)`, the same check `homebase/AssignedStorage.resolveChest` already uses - `Level.isLoaded(BlockPos)` alone returned false for freshly-generated-but-not-yet-"has chunk" positions during GameTest verification and must not be reintroduced here), returning the first candidate that is simultaneously ore-tagged-and-allowed, exposed, safe, and reachable. The search only actually runs this expensive when the companion currently has no target: while approaching or mining one, `isActive()`'s existing-target fast path just re-checks that one position.

A candidate passing the cheap block-state filters (ore/allowed/exposed/safe) is not accepted until `isReachable` confirms it too: within `MINE_RANGE` already counts as reachable for free, otherwise `companion.getNavigation().createPath(pos, 0)` plus `path.canReach()` decides, mirroring the exact idiom `ai/combat/CompanionWeaponSelectionGoal.canReachTarget` already uses for combat targets. Without this check, exposure alone let Scout commit to ore that was visible-but-sealed - a block state read has no notion of walls, so an ore block behind three blocks of solid stone with only a tiny disconnected air pocket touching one face passed every earlier check and the companion would stand there indefinitely looking at ground it could never open a path into. A candidate that fails the reachability check is recorded into `FailedTargetTracker` immediately (not just left to the approach-timeout path) so the very next scan does not re-select it, and `MAX_REACHABILITY_CHECKS` (5) caps how many real pathfinding attempts one `findTarget` call may spend, since each one is meaningfully more expensive than a block-state read.

`findTarget`'s cost is bounded by wall-clock time (`MAX_SCAN_NANOS`, 3ms), not block count: the loop checks `System.nanoTime()` every `DEADLINE_CHECK_INTERVAL` (512) visited positions and again before every reachability pathfind, bailing out to `Optional.empty()` the instant the budget is spent (the search simply resumes from scratch on the next throttled evaluation). `MAX_BLOCKS_PER_SCAN` (400,000) still exists as a hard backstop in case the clock check is ever skipped, but the time budget is what actually limits real-world cost. This replaced an earlier version that only capped the raw block-visit count: that looked cheap in GameTest's small synthetic world, but a full radius-64 scan that finds nothing (routine once the companion has cleared the ore near home) does on the order of 280,000 `BlockPos` allocations and block-state reads in one synchronous burst against a real generated world, which was long enough in practice to trigger a GC pause and a visible client stutter - confirmed by manual testing, not just theoretical. A genuinely spatial index is still the right fix if a future task needs to scan every tick rather than once per throttle window.

"Ore" is the same `c:ores` item tag `CompanionScreen.ItemCategory.ORES` already uses for the whitelist/blacklist chip pickers, checked via `state.getBlock().asItem().builtInRegistryHolder().is(ORES_TAG)` (duplicated here rather than shared with the client-only `ItemCategory` enum, since that enum lives in a `Screen` subclass); a block passes `isMinable` when it is ore-tagged, not in `getWorkJobBlacklist(MINING)`, and either the whitelist is empty or contains it - blacklist always wins, an empty whitelist means no restriction, a non-empty whitelist means "only these." "Exposed" (`isExposed`) is true if any of the six neighbors is air, holds a fluid, or otherwise cannot occlude a face; "safe" (`isSafeToMine`) additionally requires at least one of those open neighbors to not be a fluid. A target must be both: an ore block that is only reachable through a lava or water face is never targeted at all, even though it is technically "exposed," because the destroy-then-insert flow below has no notion of mining "from a particular side" - the block simply disappears and every neighboring face becomes open at once, so a fluid-only exposure is refused outright rather than accepted and then risking a lava spill. No torch placement happens yet; that is deferred to whichever of Tunnel/Branch actually needs to light a tunnel behind itself.

Reaching a target is a plain `getNavigation().moveTo` toward its center every tick the companion is outside `MINE_RANGE` (3 blocks), with `getLookControl().setLookAt` kept pointed at it; `APPROACH_TIMEOUT_TICKS` (100, 5 seconds) failing to arrive records the position as failed and clears the target rather than looping forever against an unreachable block. This is now a secondary safety net rather than the primary defense against getting stuck, since the reachability check above already refuses most unreachable targets before the companion ever commits to one; it still matters for a target that becomes unreachable after selection (a block placed mid-approach, or the world otherwise changing). `STUCK_WARNING_TICKS` (40, 2 seconds) is a separate, shorter threshold used only to color the `/dropzone debugmining` overlay - it does not affect scheduling. Once in range, `tryMineBlock` re-checks `isMinable`, calls the existing `trySwapToWeaponOfCategory(stack -> stack.getItem() instanceof PickaxeItem)` idiom from `ai/combat/CompanionWeaponSelectionGoal` to equip a pickaxe already in the hotbar - but only when the mainhand does not already hold one, since that method's "best" comparison only ranks hotbar candidates against each other and against empty, never against the currently-equipped item, so calling it unconditionally could downgrade an already-equipped better pickaxe for a worse hotbar one - then requires `tool.isCorrectToolForDrops(state)` (an iron pickaxe cannot yet mine diamond ore, and this code does not try to work around that). Drops come from `Block.getDrops(state, level, pos, blockEntity, companion, tool)` (loot-table-accurate: respects the tool and Fortune) computed before `Level.destroyBlock(pos, false, companion, 512)` removes the block with `dropBlock` deliberately false, since the drops are already captured and inserting them a second time via vanilla's own drop path would duplicate them. Each drop goes through the new `AssignedStorage.insertIntoCargo(companion, stack)` (a slot-range-bounded overload of `insert`, `[CompanionEntity.HOTBAR_SIZE, containerSize)`, so a drop can never land in a hotbar tool/weapon slot); anything that does not fit because cargo is full pops into the world at the mined position via `Block.popResource` instead of being discarded. The equipped tool takes one point of damage through `hurtAndBreak` when damageable, mirroring how combat already damages weapons.

There is still no physical item-pickup goal or entity; mining drops are inserted directly into cargo rather than dropped and then collected, an intentional simplification carried forward from the same "vacuum into cargo" reasoning break-time chest deposits already use.

#### Work Site markers (#36)

Tunnel, Branch, and Quarry (#32/#33/#35) all need a fixed origin, facing, and per-job setting (Tunnel's cross-section, for example) that - unlike Scout's roam-and-grab-what's-exposed behavior - cannot sensibly be inferred at runtime or configured per companion. `worksite/WorkSiteMarkerBlock` is the mod's first custom `Block` (registered game objects before this were entity- or menu-based only): a `BaseEntityBlock` with a vanilla `HorizontalDirectionalBlock`-style 4-way `FACING` captured at placement exactly like a furnace (`getStateForPlacement` faces the block away from the placing player), backed by `WorkSiteMarkerBlockEntity`. This revives the sign-based work-site marker idea from the original, rejected Mining attempt - but this time as global, companion-agnostic shared infrastructure that owns its own job type, settings, and excavation progress, rather than a per-companion assignment, directly addressing that attempt's #24 (silently-inferred, unpreviewable direction) and #26 (Home safe-zone vs. work-area conflict, already resolved generically by Work Radius) lessons: placement facing is exactly as previewable as a furnace's, and a site sitting outside a companion's Work Radius is simply never discovered rather than producing a special-cased error.

`BaseEntityBlock` defaults `getRenderShape()` to `RenderShape.INVISIBLE` - it assumes a block with a `BlockEntity` renders through a `BlockEntityRenderer` unless told otherwise, the same way vanilla's furnace/chest override it back to `RenderShape.MODEL`. `WorkSiteMarkerBlock` does the same; omitting it (confirmed by manual testing, not just reading the source) leaves the block's hitbox and interaction fully functional while the block itself renders as nothing, which is easy to miss since nothing logs an error for it. `workSiteMarkerPersistsFacingAndJobType` asserts `getRenderShape() != RenderShape.INVISIBLE` specifically so this can't silently regress.

A plain right-click (`useWithoutItem`) cycles the site's `WorkSiteJobType` (`TUNNEL`, `BRANCH`, `QUARRY` - extensible for a future `WOOD_CUTTING` per the epic discussion, not yet added) with an action-bar message confirming the new value. Per-job settings (Tunnel's cross-section, etc.) are deliberately **not** implemented yet - #36 ships only the job-type control; each task issue adds its own setting and its own interaction (a second click modifier, most likely) when it actually has a setting that means something, rather than this issue guessing at a value nothing consumes.

The claim is the core of "any idle companion can pick this up": `WorkSiteMarkerBlockEntity` stores `claimedBy` (a `UUID`, nullable) and `claimedAtTick` (a `long`). `tryClaim`/`renewClaim` take an **explicit current-tick parameter** rather than reading `level.getGameTime()` internally (the no-arg overloads exist only as production convenience wrappers around the explicit-tick versions) - the same shape `homebase/PendingAssignmentState`'s deadline already uses, and for the same reason: it makes the timeout boundary a plain, fast, GameTest-testable comparison instead of something that can only be exercised by waiting out real elapsed ticks. `CLAIM_TIMEOUT_TICKS` (6000, 5 minutes) is deliberately longer than the maximum break duration (`CompanionEntity.MAX_BREAK_DURATION_TICKS`, 3600) plus deposit/wander slack, so a companion's own normal break cycle never causes it to lose a claim it will resume in a few moments; a claim only actually goes stale (reclaimable by a different companion) after a genuinely abandoned gap - dismissal, death, or a bug - with no explicit release call required to recover it. This is a deliberate simplification over building a full companion-to-claim reverse index for release-on-death/dismissal: the timeout alone is sufficient and self-healing, and it reuses an already-proven pattern in this codebase rather than inventing a new one.

Discovery has to avoid repeating Scout's own lesson about unbounded world scans (see above): `WorkSiteRegistry` is a static, in-memory `Map<ResourceKey<Level>, Set<BlockPos>>` of every currently-loaded marker, populated from `WorkSiteMarkerBlockEntity.onLoad()` and cleared from `onChunkUnloaded()`/`setRemoved()` (both NeoForge `IBlockEntityExtension` hooks) - since a companion can only ever discover and reach a *loaded* site anyway, this never needs to force-load a chunk just to check it, and `WorkSiteFinder.findClaimableSite` only ever iterates this small set (expected to hold a handful of markers, not thousands of ore blocks) rather than scanning blocks. One non-obvious timing detail worth remembering before writing more code against this: `onLoad()` is **not** called synchronously from `Level.setBlockAndUpdate` - NeoForge queues freshly-added block entities and only invokes `onLoad()` from `Level.tickBlockEntities()` on the *next* tick. A GameTest that places a marker and immediately queries `WorkSiteFinder` in the same tick will find nothing; the fix (and the realistic simulation of actual gameplay, where discovery never runs in the same tick as placement anyway) is one `helper.runAfterDelay(1, ...)` between placement and the first query.

#36 ships the marker, its claim/release/timeout lifecycle, and the discovery query - all directly testable and exercised by GameTests - but it does **not** wire a companion's own tick loop to automatically scan Work Radius and claim a site, since no `WorkSiteJobType` has real excavation behavior yet to perform once claimed. That live dispatch wiring is Tunnel's (#32) to add, as the first real consumer.

The marker's current block/item model is a placeholder reusing vanilla's furnace textures (`minecraft:block/orientable` parent, `furnace_front`/`furnace_side`/`furnace_top`) so it has a real, oriented, in-game appearance without requiring new art; it is expected to get a distinct look once one exists. Its item is listed in the vanilla Functional Blocks creative tab (`BuildCreativeModeTabContentsEvent`) so it is obtainable without a `/give` command.

## Rendering and local skins

The renderer selects a classic or slim vanilla player model and matching armor layer. Armor hiding temporarily makes selected armor slots appear empty only during the renderer's `try/finally`-bounded render call, preserving gameplay equipment. Hand items are suppressed while sleeping.

Local skins are read from `<game directory>/dropzone/skins/classic` and `slim`. Filenames are lowercased and every invalid resource-path character becomes `_`; the resulting ID is `<variant>/<sanitized-stem>`. Empty sanitized names are skipped. The display name remains the original filename stem.

Client renderer setup performs the initial scan before any world renders a companion, so a persisted ID resolves without opening Customize after reload or reconnect. Opening Customize scans at most once again per screen, while Refresh rescans and re-registers every active texture so changed pixels appear immediately. Files are sorted case-insensitively with a natural tie-breaker; the first sanitized ID wins and later collisions are logged and skipped. Deleted IDs release their texture registrations. I/O and runtime decoding failures are logged and skipped. Missing selected IDs fall back to classic Steve without changing the entity's stored selection, so restoring the asset and refreshing makes it usable again.

Skin IDs, not PNG bytes, are synced and persisted. Every multiplayer client must have the same local files to see the same appearance.

## Payload and authority contracts

The payload protocol version is `"1"`. Twenty-seven server-bound payloads cover mode, stance, profile, inventory opening, two assignment starts, home radius, work radius, breaks-enabled, break duration, Job Timer, home duty, dismissal, release, armor visibility, lantern preference, skin, name, tether, Wander radius, and the seven Work-tab mutations (job enabled, all-jobs-enabled, job order, job field, job slider, job task toggle, job item add/remove). Four client-bound payloads carry a bounded debug path snapshot and cache-clear scope, plus a mining-target snapshot and its own cache-clear scope.

Every server mutation handler resolves the entity ID from the sending player's current level and requires ownership. Inventory opening additionally requires the same interaction-reach predicate as the menu's ongoing validity check. Home and Wander radii are clamped again by entity setters. Name and skin codecs cap encoded strings at 32 and 64 characters respectively; the name handler trims and caps again, and the skin setter enforces its cap for both payload and NBT input.

[NeoForge invokes registered payload handlers on the main game thread by default](https://docs.neoforged.net/docs/networking/payload/) because registration never selects the network thread. A `ConcurrentHashMap` is therefore not required for pending assignments under the current registration.

Client-only setup is split by responsibility. `DropzoneClientSetup` is `Dist.CLIENT`-restricted and handles renderer, menu-screen, and debug-sink registration events. `DropzoneClient` handles client interaction and render events. The loader routes each subscriber method to the event bus appropriate for its event type. Common entity interaction returns success without referencing a client screen class.

## Debug behavior

`/dropzone debugcombat`, `/dropzone debugpath`, and `/dropzone debugmining` require permission level 2 and reset on restart. Combat debug is a process-wide boolean and logs target changes, sensor decisions, healing phases, retreat, kiting, and attacks. Path debug and mining debug are both scoped to the invoking player's UUID (`DebugSettings.pathDebugViewers`/`miningDebugViewers`, an identical shape) and publish only to that enabled, authorized player when the companion is tracked; both share `DebugPacketDistribution.sendToAuthorizedTrackingPlayers` for the tracking-range/permission check, `DebugLifecycleListener`'s logout/20-tick-permission-sweep/server-stop cleanup, and the `ClientXDebugCache` (5-second entry timeout) plus render-stage-hook shape. Permission loss revokes both automatically. Mining debug renders a filled highlight box over the companion's current mining target every 5 ticks it is set (`CompanionMiningController.publishMiningDebug`, gated on `DebugSettings.hasMiningDebugViewers()` so it costs nothing when no one is watching) - green while approaching or mining normally, red once the approach has run past `STUCK_WARNING_TICKS` without reaching range, with a floating text label repeating that state; a target that is cleared (finished, invalidated, or timed out) sends the paired clear payload the same tick. The Home Radius and Work Radius overlays are separate client-local toggles (`HomeRadiusDebugState`/`WorkRadiusDebugState`, an identical shape) keyed by runtime entity ID and not persisted; both render via the shared `RadiusCircleRenderer` as a crisp boundary line plus a low-alpha translucent vertical wall (`RenderType.debugQuads()`, 12 blocks tall starting 2 blocks below home) around the same circle, in different colors, so the boundary reads clearly through terrain/foliage at a distance and either or both radii can be shown at once. Mining debug's box and its floating text are two separate `bufferSource.endBatch()` passes rather than one interleaved loop, for the same reason the radius overlays already split their circle and wall passes: debug `RenderType`s outside the renderer's small fixed set share one dynamic fallback buffer, and requesting a second one before the first finishes drawing force-flushes it mid-loop and crashes with `IllegalStateException: Not building!`.

Debug facilities are diagnostics, not test coverage.
