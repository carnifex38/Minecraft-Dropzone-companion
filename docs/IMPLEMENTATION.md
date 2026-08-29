# Implementation contracts and rationale

This document owns the detailed behavior, constants, compatibility assumptions, and failure modes that are not obvious from names and types alone. `ARCHITECTURE.md` owns the system map, `DEVELOPMENT.md` owns validation, and hand-maintained source and configuration intentionally contain no explanatory comments.

The descriptions below are current-state documentation. A known defect is described as a defect rather than restated as intended behavior.

## Source policy

- Keep Java, Groovy build logic, properties, metadata templates, ignore rules, attributes, and launcher scripts free of explanatory comments. Generated Gradle wrapper scripts and documentation are exempt.
- Use names and types for local intent. Put cross-class contracts, external API assumptions, tuning rationale, and known limitations here.
- Do not preserve milestone diaries, debugging transcripts, issue conversations, or claims that merely paraphrase the next statement.
- When implementation changes invalidate a section, update this document in the same change.

## Entity and lifecycle contracts

`CompanionEntity` is a persistent `TamableAnimal`, never despawns because of player distance, cannot breed, and does not treat any item as vanilla breeding food. It is both the shared companion aggregate and the concrete humanoid species. `SpiderCompanionEntity` inherits that aggregate as a second registered species. Both have vanilla equipment slots plus a separate 36-slot `SimpleContainer`.

Spider companions use the vanilla spider dimensions of 1.4 blocks wide by 0.9 blocks high with a 0.65-block eye height. Their base renderer uses `SpiderModel`, the vanilla spider texture, and the emissive spider-eye layer, giving eight walking legs without a custom base-model asset. Main-hand and off-hand items render at the animated tips of the right and left front legs at an enlarged scale, with tool heads oriented upward and the grip aligned farther down the handle. Equipped helmets cover the head, chestplates cover the thorax, leggings cover the abdomen, and one equipped boots stack renders eight boot caps. They expose a 24-bit RGB body tint instead of the humanoid skin picker. The tint is synced, saved as `SpiderTint`, clamped to `0x000000..0xFFFFFF`, and defaults to white for older saves. They do not expose armor-visibility controls, so equipped armor always renders.

Wall climbing follows vanilla spider state semantics while preserving this project's custom navigation. `SpiderCompanionEntity` owns one synced transient byte whose low bit is set server-side whenever `horizontalCollision` is true. During navigation toward a target more than one block below, collision within 0.12 blocks of the horizontally expanded body also maintains the bit while airborne. `onClimbable()` reads that bit, so vanilla movement physics supplies upward wall motion and limits wall descent while contact continues. A controlled descent resets fall distance while gripping the wall. The bit is deliberately absent from NBT because it is reconstructed from collision after load. Cobwebs do not apply stuck-in-block slowdown.

`SpiderCompanionNavigation` extends `CompanionPathNavigation`, retaining custom jump edges, failure memory, and authorized path-debug packets. It also remembers the last requested block/entity position and applies the same final-target movement fallback as vanilla `WallClimberNavigation` after the ordinary path is exhausted. Unlike vanilla's fallback, being in the target's column but still above it does not count as arrival, allowing a lower target to drive controlled descent. Spider climbing is target-driven rather than free ceiling traversal: losing both collision and descent wall proximity clears climbing, and no persistent wall attachment or ceiling-crawling state exists.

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

`CompanionScreen` is not backed by a server menu. It applies mode, stance, profile, tether, lantern, duty, radius, appearance, and name changes optimistically to the client replica before sending owner-only payloads, so rebuilt labels, previews, and rapid toggles use the latest local selection. Humanoids receive the local skin controls; spiders receive three 0..255 color-channel sliders and a white reset. The server remains authoritative and validates each mutation independently.

Home-radius and Wander-radius sliders send values without rebuilding. Home-radius visibility is client-local. Home and storage assignment close the screen after arming the server-side interaction. Release uses a two-click local confirmation before sending its irreversible payload and closing.

The inventory screen is a real `AbstractContainerScreen` over `CompanionMenu`. Armor-hide controls send separate payloads and only affect rendering. Entity previews use scissoring and model transforms rather than spawning a second entity.

### Work tab shell (pre-Milestone 6)

The Work nav item and its per-category card are a UI-only mock, not a feature. `WorkCategoryDef` (id, label, icon, one field, up to three sliders, task-toggle labels, item chip groups) is a fixed table for all seven categories (Mining, Fishing, Farming, Husbandry, Wood Cutting, Cooking, Crafting). `WorkCategoryState` holds the mutable selections per category — field index, slider indices, task-toggle flags, item selections, enabled flag — entirely as `CompanionScreen` instance state, created fresh (`ensureWorkInitialized`) the first time the tab is opened per screen instance. Nothing here reaches `CompanionEntity`, is NBT-persisted, or is synced: closing and reopening the screen resets every Work-tab selection and the job order to defaults.

Item chip groups are not hardcoded strings: `WorkChipGroupDef` carries an `ItemCategory` enum whose `candidates()` scans `BuiltInRegistries.ITEM` against a `Predicate<Item>` — a NeoForge convention tag (`c:ores`, `c:crops`, `c:foods`), the vanilla `ItemTags.LOGS` tag, or `item -> true` for Crafting's full-registry pool — so modded items appear automatically without any mod-specific code. Selections are stored as `ResourceLocation` (registry id), not `Item` references. Mining and Wood Cutting use the same category for both their whitelist and blacklist groups; Cooking and Crafting are whitelist-only (no blacklist); Fishing has no item filter at all, since catches are random; Husbandry has no item filter either, using four task toggles (Collect Milk/Shear Wool/Collect Eggs/Auto-Slaughter Surplus) and a Slaughter Threshold slider instead. Picking an item replaces the category card with a searchable `ItemCandidateGrid` (already-selected items excluded) via `CompanionScreen.itemPicker`; Cancel or a pick both return to the normal card.

Every `FieldRow` (Mode/Stance/Profile in Behavior, and each Work category's own field) opens a full-option list via `CompanionScreen.fieldPicker`, replacing the card content the same way the item picker does, rather than cycling through options on repeated clicks.

Dragging a `WorkJobRow` by press-drag-release reorders the local job list; while dragging, `CompanionScreen.renderWorkDragOverlay` draws a floating ghost of the row following the cursor and an insertion line at the computed drop index, reading live mouse position each frame rather than driving the drag through `mouseDragged`.

Milestone 6 should replace `WorkCategoryState` with entity-backed, synced, payload-driven equivalents and keep the same visual/interaction shape.

## Rendering and local skins

The renderer selects a classic or slim vanilla player model and matching armor layer. Armor hiding temporarily makes selected armor slots appear empty only during the renderer's `try/finally`-bounded render call, preserving gameplay equipment. Hand items are suppressed while sleeping.

Spider armor is code-defined geometry baked as separate inner and outer model layers. Helmet, torso, and boot cubes retain vanilla armor proportions, texture axes, and outward face normals. The torso cubes receive a negative quarter-turn pitch before nonuniform scaling fits them to the thorax and abdomen, placing the opaque humanoid front panels on the spider's dorsal surface. Nested quarter-turn transforms place one standard boot cube along each horizontal leg. Each render copies the current transforms from `SpiderModel`, so the helmet follows head look rotation and all eight boot parents follow their corresponding walking legs. Leggings use the inner armor texture; the other slots use the outer texture. Material layers use NeoForge's client armor-texture and tint hooks, while vanilla trim-atlas and glint passes are applied to the fitted geometry. Armor items with entirely custom humanoid geometry are intentionally fitted to the spider geometry instead of substituting their humanoid model.

Local skins are read from `<game directory>/dropzone/skins/classic` and `slim`. Filenames are lowercased and every invalid resource-path character becomes `_`; the resulting ID is `<variant>/<sanitized-stem>`. Empty sanitized names are skipped. The display name remains the original filename stem.

Client renderer setup performs the initial scan before any world renders a companion, so a persisted ID resolves without opening Customize after reload or reconnect. Opening Customize scans at most once again per screen, while Refresh rescans and re-registers every active texture so changed pixels appear immediately. Files are sorted case-insensitively with a natural tie-breaker; the first sanitized ID wins and later collisions are logged and skipped. Deleted IDs release their texture registrations. I/O and runtime decoding failures are logged and skipped. Missing selected IDs fall back to classic Steve without changing the entity's stored selection, so restoring the asset and refreshing makes it usable again.

Skin IDs, not PNG bytes, are synced and persisted. Every multiplayer client must have the same local files to see the same appearance.

Spider tint values, not generated PNG bytes, are synced and persisted. `SpiderTintTextureCache` opens the vanilla spider resource selected by the current resource pack, uses the brightest source channel as each pixel's shade, scales the selected RGB channels by that shade, and registers a `DynamicTexture` named by the six-digit RGB value. This preserves texture contrast while allowing saturated colors even though the original art is brown. White bypasses generation and remains pixel-identical to vanilla. A client shares generated variants across every spider, retains at most 64 in access order, and releases the least-recently-used texture before adding another. Client session changes and resource reload release the whole cache; the next render regenerates only visible required colors. A generation failure logs once per cache lifetime and falls back to the vanilla texture.

## Payload and authority contracts

The payload protocol version is `"1"`. Seventeen server-bound payloads cover mode, stance, profile, inventory opening, two assignment starts, home radius, home duty, dismissal, release, armor visibility, lantern preference, humanoid skin, spider tint, name, tether, and Wander radius. Two client-bound payloads carry a bounded debug path snapshot and cache-clear scope.

Every server mutation handler resolves the entity ID from the sending player's current level and requires ownership. Species-specific appearance handlers also require the matching entity capability: humanoid skin requests reject spiders, and spider tint requests reject humanoids. Inventory opening additionally requires the same interaction-reach predicate as the menu's ongoing validity check. Home and Wander radii and spider tint are clamped again by entity setters. Name and skin codecs cap encoded strings at 32 and 64 characters respectively; the name handler trims and caps again, and the skin setter enforces its cap for both payload and NBT input.

[NeoForge invokes registered payload handlers on the main game thread by default](https://docs.neoforged.net/docs/networking/payload/) because registration never selects the network thread. A `ConcurrentHashMap` is therefore not required for pending assignments under the current registration.

Client-only setup is split by responsibility. `DropzoneClientSetup` is `Dist.CLIENT`-restricted and handles renderer, menu-screen, and debug-sink registration events. `DropzoneClient` handles client interaction and render events. The loader routes each subscriber method to the event bus appropriate for its event type. Common entity interaction returns success without referencing a client screen class.

## Debug behavior

`/dropzone debugcombat` and `/dropzone debugpath` require permission level 2 and reset on restart. Combat debug is a process-wide boolean and logs target changes, sensor decisions, healing phases, retreat, kiting, and attacks. Path debug is scoped to the invoking player's UUID and publishes current path and jump state only to that enabled, authorized player when the companion is tracked. Permission loss revokes it automatically. The Home Radius overlay is a separate client-local toggle keyed by runtime entity ID and is not persisted.

Debug facilities are diagnostics, not test coverage.
