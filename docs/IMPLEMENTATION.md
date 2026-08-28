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

The current Passive implementation gates target acquisition but does not cancel an already-running target goal or clear the current target. A companion switched to Passive during combat can therefore continue the existing fight. This is a known correctness defect, not an intended exception.

Same-owner ally detection currently compares live owner entity objects. When the owner is offline and cannot be resolved, companions cease recognizing same-owner pets as allies. Sweep damage can therefore hit them. Target selection still refuses to intentionally attack any tamed animal.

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

`homeDimension` and the Wander anchor are server-only. The Wander anchor is not saved separately; restoring a present `Mode=WANDER` key through `setMode` captures the loaded entity position. A save with the `Mode` key entirely absent retains the synced Wander default without calling `setMode`, leaving the anchor null until Wander is selected; this is a compatibility gap. Dismissal requests, well-fed timers, consumption phases, goal timers, path execution state, jump failure memory, and pending block assignments are transient.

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

Healing chooses from hotbar indices `0..8`. Splash and lingering potions are moved to the main hand for a 10-tick windup and thrown downward at velocity `0.35`. Food and drinkable potions use the off hand. Food delegates consumption to vanilla item use, then grants the well-fed window. Drinkable potions maintain their own duration counter and apply potion contents through the entity helper.

The implementation temporarily empties the source hotbar slot, equips the entire stack, and later restores the remaining stack and displaced hand item. The inventory menu does not reserve those locations. Player edits during consumption can be overwritten, and ending item use early can award well-fed regeneration without consuming food. This item-loss/exploit window is a known correctness defect.

Two goals own separate `CompanionHealingConsumption` instances: ordinary healing and emergency retreat. Goal `stop` calls `cancel` so a preempted attempt restores its hand state.

## Navigation and jump execution

`CompanionPathNavigation` uses `CompanionNodeEvaluator`, enables passing and opening doors, and triples the vanilla visited-node budget. Entity paths use the target's most recent grounded block while it is airborne, held in a weak-key map.

The evaluator first retains every vanilla walking neighbor, then considers 2- and 3-step landings in all eight horizontal directions. It only proposes a jump when an intermediate position is not `WALKABLE`, the two-block-high rough arc is collision-free, and the first non-open landing found at or below takeoff height is `WALKABLE`. Descending landings are bounded by the entity's fixed safe-fall height of 3. Jump candidates add a cost malus of `3 * three-dimensional distance`.

Jump candidates are currently created as fresh `Node` objects rather than using the evaluator's coordinate cache. Vanilla A* stores open/closed and score state on each object, so identical coordinates can be reintroduced repeatedly and reverse jump edges can consume the visited-node budget. This is a known correctness and performance defect. A repair must represent edge-specific jump cost without mutating the ordinary walking node's shared cost.

Execution recognizes a jump when consecutive path nodes differ by at least two horizontal blocks. It starts sprinting one node before takeoff, normally requires 0.35 blocks of run-up past the takeoff center, and waives that check for an immediate chained jump. Before launch it rejects a missing solid-render floor, centers the entity on takeoff, points it at the landing, and clamps horizontal speed between the simulated minimum and 125% of that minimum.

The vertical simulation uses gravity `0.08`, drag `0.98`, initial jump velocity `0.42`, and an 80% airtime safety margin. A landing within 1.2 blocks of the target is accepted, horizontal momentum is zeroed, and the entity is centered on the landing block. Controlled jumps reset fall distance while airborne and fail after 24 ticks. Failed edges are excluded for 15 seconds and navigation stops so the owning goal can recompute.

`JumpFailureTracker` never removes expired entries and combines two packed block positions with `from * 31 + to`, which is collision-prone. Long-lived traveling companions can accumulate stale entries; this is a known memory/correctness defect.

Path-debug payloads are sent only when the physical process is a client, which supports an integrated server but not a dedicated server. Debug status is written into the entity custom-name field. Disabling debug hides that name without restoring the original, so path debugging can destroy a player-assigned name and persist a debug label. Use an unnamed disposable companion for path debugging until this is fixed.

## Home assignment and lifecycle

Starting Home or Base Storage assignment stores one transient record per player UUID containing a runtime companion entity ID and assignment type. Starting another assignment overwrites the first. The static map has no timeout or logout cleanup, and entity IDs are not durable across dimension changes or entity replacement.

Completion listens for a server-side sneak-right-click and rechecks that the entity still exists in the player's current level and is owned by that player. Home stores the position adjacent to the clicked face. Base Storage stores the clicked block position and accepts block entities implementing `Container`. Successful assignment cancels normal block interaction.

The listener currently removes pending state before validating the clicked block. An invalid Base Storage click therefore cancels assignment instead of preserving the intended forgiving assignment flow. This is a known UX defect.

Dismissal requires a pending request, a home, and a currently resolvable owner. It tries up to five random destinations away from the owner within a 20-by-8 search region. Path start is retried up to 20 times. The companion vanishes when line of sight to the owner breaks or distance reaches 24 blocks, with an immediate fallback when no walk-away route starts. Teleport occurs only when the stored home dimension equals the current dimension; successful arrival selects Home mode.

`HomePositioning` searches upward at most 16 blocks and accepts the first feet block with an empty collision shape and no fluid. It does not validate headroom, supporting floor, the full entity bounding box, chunk/world-border state, or neighboring collision shapes. Failure returns the original unsafe position, which dismissal and death recovery teleport to unconditionally. Calls to this method must not be treated as proof of safety.

## Home idle behavior

Home movement uses vanilla `Mob.restrictTo` with the stored home and radius. The restriction is a three-dimensional sphere. The radius overlay is only a horizontal client rendering.

At night (`dayTime % 24000 >= 13000`), the sleep goal scans from two blocks below home through six blocks above it. It scans the full square from `-radius` through `+radius` in both horizontal axes every 100 ticks until a bed is found, then walks within 2 blocks and sleeps at the head half. A visible monster within Home Radius is checked every 10 ticks and wakes it; wake cooldown is 100 ticks.

At radius 64, one failed bed scan performs 149,769 block-state reads in one tick per companion. It returns the first scan-order bed rather than the nearest. It also reads vanilla `BedBlock` properties before proving a custom tagged bed provides them, so some modded beds can throw. Both are known defects.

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

The two panels reuse vanilla 176-by-166 inventory geometry with an 8-pixel gap. `stillValid` requires a living companion, ownership, and a four-block interaction range. The open-menu payload checks ownership but not initial distance; vanilla container-click handling calls `stillValid` before applying a click.

Equipment slots call `LivingEntity.onEquipItem` before updating their container so attribute/equip transitions occur. Armor slots accept only their matching equipment category and have stack size one; hand slots use normal stack limits. Companion equipment storage is adapted through `EquipmentSlotContainer`, ensuring main-hand changes pass through `CompanionEntity.setItemSlot`.

Shift-click from any companion slot or player armor slot moves into the player's main inventory/hotbar. Shift-click from player inventory first fills an empty matching off-hand or armor slot on the companion, then the corresponding player slot, otherwise shuffles between player inventory and hotbar. It intentionally does not infer arbitrary main-hand equipment and does not route general items into companion cargo.

The companion's hotbar and hand slots remain live while AI healing moves the same stacks, which creates the healing transaction defect described above.

## Control screen and client state

`CompanionScreen` is not backed by a server menu. It reads the currently synchronized entity and sends owner-only settings payloads. Mode, stance, profile, tether, lantern, and duty handlers send a packet and immediately rebuild controls. The rebuild occurs before the server round trip updates entity data, so labels and captured toggle values are stale until another rebuild occurs. Rapid clicks can resend the same old value.

Home-radius and Wander-radius sliders send values without rebuilding. Home-radius visibility is client-local. Home and storage assignment close the screen after arming the server-side interaction. Release uses a two-click local confirmation before sending its irreversible payload and closing.

The inventory screen is a real `AbstractContainerScreen` over `CompanionMenu`. Armor-hide controls send separate payloads and only affect rendering. Entity previews use scissoring and model transforms rather than spawning a second entity.

## Rendering and local skins

The renderer selects a classic or slim vanilla player model and matching armor layer. Armor hiding temporarily makes selected armor slots appear empty only during the renderer's `try/finally`-bounded render call, preserving gameplay equipment. Hand items are suppressed while sleeping.

Local skins are read from `<game directory>/dropzone/skins/classic` and `slim`. Filenames are lowercased and every invalid resource-path character becomes `_`; the resulting ID is `<variant>/<sanitized-stem>`. Empty sanitized names are skipped. The display name remains the original filename stem.

Texture IDs are registered once per process. Refresh rescans filenames but does not re-upload changed pixels for an already-registered ID. Two filenames that sanitize to the same ID overwrite the entry map nondeterministically while retaining the first registered texture. Invalid/unreadable PNGs are logged and skipped when they raise `IOException`; other image-decoding failures are not caught. Missing selected IDs fall back to classic Steve.

Skin IDs, not PNG bytes, are synced and persisted. Every multiplayer client must have the same local files to see the same appearance.

## Payload and authority contracts

The payload protocol version is `"1"`. Sixteen server-bound payloads cover mode, stance, profile, inventory opening, two assignment starts, home radius, home duty, dismissal, release, armor visibility, lantern preference, skin, name, tether, and Wander radius. One client-bound payload carries a debug path snapshot.

Every server mutation handler resolves the entity ID from the sending player's current level and requires ownership. Home and Wander radii are clamped again by entity setters. Name and skin codecs cap encoded strings at 32 and 64 characters respectively; the name handler trims and caps again. The skin setter does not independently cap values loaded from NBT.

[NeoForge invokes registered payload handlers on the main game thread by default](https://docs.neoforged.net/docs/networking/payload/) because registration never selects the network thread. A `ConcurrentHashMap` is therefore not required for pending assignments under the current registration.

Client-only renderer, screen, debug cache, and overlay registration lives in `DropzoneClient` behind `Dist.CLIENT`. `CompanionEntity.mobInteract` still contains a direct reference to `CompanionScreen` inside a client-side branch; future common code should prefer a client event boundary rather than adding more client symbols.

## Debug behavior

`/dropzone debugcombat` and `/dropzone debugpath` require permission level 2. Flags are process-local static booleans and reset on restart. Combat debug logs target changes, sensor decisions, healing phases, retreat, kiting, and attacks. Path debug publishes the current path and jump state in the integrated-client setup. The Home Radius overlay is a separate client-local toggle keyed by runtime entity ID and is not persisted.

The debug path's use of custom names and its dedicated-server limitation are documented under navigation. Debug facilities are diagnostics, not test coverage.
