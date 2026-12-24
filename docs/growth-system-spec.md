# Dropzone Companion - Companion Growth (Perk Tree) (draft v1)

Status: DRAFT written 2026-12-19; Growth M0 spike run the same day (Appendix C). Growth M1 (the foundation), Growth M2 (the effects), Growth M3 (Combat XP from the owner's orbs), Growth M4 (the tab) and Growth M5 (the Life bond) are built as of 2026-12-19, and nothing after them is. Where the built code settled something this document left open, the section says so. Target: Minecraft 1.21.1 and NeoForge 21.1.248 only. The decisions in section 0 were reviewed with the maintainer on 2026-12-19; each row says whether it was decided, taken as the default without asking, or proposed and awaiting a yes. Milestones are named "Growth M1" and so on, never bare M-numbers.

Design brief for the maintainer and the repository agents. The companion already has a bond (`RelationshipTier`) but no growth: nothing it does makes it stronger. This document adds two growth meters and a perk tree: a **Combat** track that levels from experience orbs, and a **Heart** track that opens as the bond with the owner deepens, ending in a secret **Life bond** tier (Spouse or Sworn Friend). The player picks one of two perks at each tier, in the manner of Conan Exiles followers and Battlefield V vehicle branches. The tree was designed through interactive mockups on 2026-12-17 to 2026-12-19; section 5 is its final perk list.

**Design principle running through all of it: a perk is content, not code, and the whole feature is removable.** The core ships a small fixed vocabulary of effect types (section 4.3) and the perks, trees, and numbers are data files. Every perk changes only the companion or other companions, never the player. If the feature turns out to be unwanted, it is switched off by one data value, or deleted by removing one package and a short, listed set of call sites (section 3.4).

---

## 0. Decisions for the maintainer

| # | Decision | Answer | Status |
| --- | --- | --- | --- |
| D1 | How does Combat XP reach a companion? | Shared orbs: when the owner picks up an experience orb, every companion of that owner within 32 blocks gains 50% of the orb's value as Combat XP (no splitting between companions). Nothing in the mod collects orbs today, so this needs no pickup goal. Kill-based XP and companions collecting orbs themselves were rejected. | Decided 2026-12-19 |
| D2 | Where does a companion's growth state live? | A field on `CompanionEntity` with NBT read and write in `addAdditionalSaveData` and `readAdditionalSaveData`, like `Relationships`. Four lines in the entity. (The alternative is the entity's persistent data tag, zero edits, precedent in `AnimalCopyKeeper`.) | Default, not asked |
| D3 | Where does the master switch live? | A data file (`rules.json`, section 4.1) with `enabled`. The mod has only client config files today and the race spec avoids a new config file in its format 1 for the same reason; a datapack can override the value. (The alternative is a `ModConfig.Type.SERVER` file.) | Default, not asked |
| D4 | Reset | A Reset button on the Growth tab, free, behind a confirm. It clears every pick, Combat and Heart, including a Life bond, so a player can redo a companion. Combat XP and level are kept, and Heart picks come back as waiting picks because Heart tiers come from the bond, which is not touched. If the companion holds a Life bond keepsake (D6), it drops at the companion's feet. No respec token. | Decided 2026-12-19 (the maintainer widened it from Combat-only) |
| D5 | How does bond rise? | Gifts stay as they are (liked +10, loved +20, disliked -8, hated -20, golden food +35), and a slow passive gain over time together is added as its own small slice before Growth M5, so the Heart track is reachable without a gift stockpile. The slice is specified in `docs/passive-bond-spec.md`: 1 point per minute following the owner, capped at 12 per 20-minute window, flat across tiers, so Bonded takes about 19 hours of play with time alone. | Decided 2026-12-19; slice built 2026-12-19 |
| D6 | Life bond tokens | Two new crafted items, the promise ring (Heart of the Sea, gold ingot, diamond) and the oath charm (Echo Shard, amethyst shard, gold ingot). They are not equippable. Offering one moves it out of the player's inventory and the companion keeps it: it is stored as an item stack in the companion's growth state and shown on the Growth tab. It leaves the companion only by Reset (D4) or release (D12), when it drops at the companion's feet and can be offered again. A companion that dies in the party keeps it. The riddle's last line describes the crafting. Textures come from the maintainer. | Decided 2026-12-19 |
| D7 | "One Spouse and one Sworn Friend per player, on different companions" | Dropped. Item rarity is the limit (Heart of the Sea is one per buried treasure chest). There is no `SavedData`, no cleanup, and no cross-companion check. | Decided 2026-12-19 |
| D8 | Do picks stop working when the combat profile changes? | No. Lanes (Melee, Ranged, Magic) gate only which picks the Growth tab offers. Chosen perks keep applying whatever the profile is; a perk with nothing to act on does nothing. | Decided 2026-12-19 |
| D9 | Old saves | A companion without a `Growth` tag starts at Combat level 0 with no free picks. Its Heart track reads its existing bond points, so earned tiers appear as waiting picks. | Default, not asked |
| D10 | When does the Vow tier open? | At the Bonded tier (700 points), right after the Bonded perk. Points are not capped, so a higher threshold stays possible later (one number in the tree file). | Decided 2026-12-19 |
| D11 | Hit-site damage service | Built inside the growth package in Growth M2. Extract it to a shared place when Races M7 (race spec) becomes the second consumer, as `docs/ARCHITECTURE.md` asks. | Default, not asked |
| D12 | When does the keepsake leave the companion? | Only when you release the companion or Reset its perks (D4). Then it drops at the companion's feet as an ordinary item, and you can offer it again, to the same companion or another. Release also clears the Life bond pick, so the item and the bond never separate; it is one added call in `CompanionEntity.release()`. A companion that dies in your party keeps it: `CompanionDeathRecoveryListener` revives every tame companion, so death never moves the item. No death listener and no death drop. | Decided 2026-12-19 |

---

## 1. Goals and non-goals

Goals:

- **Standalone and removable.** With the master switch off, or with no tree loaded, every companion behaves exactly as today. Removing the feature is a documented list of edits (section 3.4).
- **A perk is a file.** JSON plus a lang entry. Rebalancing or cutting a perk is a data change, not a code change.
- **Companion-only effects.** Every effect is an attribute modifier on the companion, a multiplier or check in the damage events, or an effect on other companions found by scanning nearby companions. No effect changes the player, and no effect adds an AI goal.
- **Two tracks, one pick per tier.** Combat (levels 5, 10, 15, 20, 25) is shaped 1-3-1-3-1: tiers I, III, and V are shared, tiers II and IV split into Melee, Ranged, and Magic lanes. Heart (Friend, Close, Bonded, Vow) ends in a secret fifth tier. No perk has a drawback; the choice is the cost.
- **Expandable.** A race, a personality, or a unique companion can add innate perks or a different tree through the same data (Growth M6).
- **Existing patterns.** `PersonalityRegistry` for loading and roster sync, owner-checked payloads, `@EventBusSubscriber` listeners such as `CompanionRetreatDamageListener`, JUnit for pure logic and GameTests for entity behavior.

Non-goals:

- **The Hands tree.** A work-time track was designed and parked on 2026-12-19. The format reserves a `tracks` list so it can be added later without changing anything here.
- **Anything that touches the player**: player damage, healing, food, or buffs.
- **A scripting language.** An odd perk becomes a new named effect type in code, never an expression system.
- **Minecraft 1.20.1.** A port would reimplement the effect interpreter and event hooks (attribute modifier ids, damage event names, and tag directory names differ) and reuse the perk, tree, and lang files. Out of scope until the 1.21.1 build is settled.
- **Any new config file in format 1** (D3).

---

## 2. What the player sees

A seventh tab on the companion window, Growth (listed second, right under Behavior), with a badge showing the number of picks waiting. Left: the companion's head, profile, a Combat level bar (experience from orbs), a Bond bar (the existing tiers), a "picks waiting" count on each, Reset (free, behind a confirm), and the Life bond keepsake the companion holds, if any. Right: a tall tree that scrolls with the wheel or by dragging, Combat on the left and Heart on the right, with the tier numbers I to V down the side. Clicking a node opens its detail below the tree: "The decision" (what the two options trade), then the cards with name, effect, a "Suits ..." line, and a Choose button. Lanes not used by the companion's profile are greyed out. The Life bond tier is two dashed "?" nodes captioned "???" until a Vow is sworn, then two nodes, each with a riddle.

The interactive mockup is not stored in the repository; section 5 is its content.

---

## 3. Architecture

### 3.1 What lives where

| Piece | Path | Side | Purpose |
| --- | --- | --- | --- |
| Rules | `data/<ns>/dropzone/growth/rules/<path>.json` | server | master switch, XP share, level cap, damage caps (format 1 reads only `dropzone:default`) |
| Perk | `data/<ns>/dropzone/growth/perk/<path>.json` | server | effects with their numbers, icon, optional mod requirement |
| Tree | `data/<ns>/dropzone/growth/tree/<path>.json` | server | tracks, tiers, lanes, unlocks, which perks sit in which slot |
| Token tags | `data/<ns>/tags/item/growth/<name>.json` | server | the items a Life bond option accepts (1.21 tag directories are singular) |
| Names | `assets/<ns>/lang/<locale>.json`, keys `dropzone.growth.perk.<ns>.<path>.name`, `.effect`, `.suits` | client | display text; `.effect` takes the perk's formatted numbers as arguments so the text never drifts from the data |
| Icons | an item id in the perk file (vanilla, except the two Life bond perks, which use their keepsake items) | client | node icon and card icon, no new textures |

A perk id is the `<ns>:<path>` of its file, derived exactly as personality ids are. Directory names follow the race spec's `dropzone/<kind>` convention; the existing personality loader reads a bare `personality` directory.

### 3.2 Components

Common (new package `growth/`, with subpackages):

- `growth/data`: `PerkDefinition`, `TreeDefinition`, `GrowthRules` (records with codecs), `GrowthRegistry` (a `SimpleJsonResourceReloadListener` added through `AddReloadListenerEvent`, with a `revision()` counter that increments on every reload), and the validator.
- `growth/effect`: the effect types (section 4.3) and `ActiveGrowth`, the compiled form of one companion's picks.
- `growth/state`: `CompanionGrowth` (the saved record), `GrowthLevels` (the experience curve, pure), `GrowthPicks` (pick validation, pure).
- `growth/listener`: `@EventBusSubscriber` classes for the damage events, the death event, the arrow join event, the owner's experience pickup, and the throttled per-companion tick.
- `growth/network`: payloads and one `register` method, called by a single line in `Dropzone.registerPayloads`.

Client (new package `client/growth/`, all `Dist.CLIENT`): the Growth tab builder, the tree widget, and the client cache of definitions and state. `CompanionScreen.Tab` gains one entry and one builder call.

Reuse before duplication: `GrowthRegistry` copies the load, parse, log, and roster-send shape of `PersonalityRegistry` (parse with `JsonOps.INSTANCE` and a codec, `resultOrPartial` to log and skip, publish an immutable map, send to players holding the channel). `docs/ARCHITECTURE.md` says to extract only when a behavior gains a second consumer; Races M1 is already planned as the second consumer of that shape, so prefer extracting a small shared base only if it leaves `PersonalityRegistry`'s behavior and tests unchanged; otherwise copy and note it.

### 3.3 What the core never does

No class outside `growth/` and `client/growth/` names a perk. No perk id, lane, or number is hardcoded in Java. The core does not name an addon. Integration with a mod the core already adapts to (Iron's Spells 'n Spellbooks) stays in data: a perk may declare `requires_mod`, checked with the existing `ModIntegrations` presence checks, and its attribute id is resolved from the registry by string at apply time, so there is no compile-time reference.

### 3.4 The removal seam

Deleting the feature is exactly these edits and nothing else:

1. Delete `growth/` and `client/growth/`.
2. `CompanionEntity`: the `growth` field, its getter, its two NBT lines (D2), and one call in `release()` (D12).
3. `CompanionEntity.performRangedAttack`: the arrow-speed multiplier on `launchSpeed` (one line).
4. `CompanionRangedAttackGoal`: a `start()` override that sets the bow interval (the goal has none today; vanilla's `setMinAttackInterval` is public).
5. `META-INF/accesstransformer.cfg`: one line making `AbstractArrow.setPierceLevel` public, for Piercing Arrows (private in 1.21.1; the pierce level otherwise comes only from the firing weapon's enchantments). The file already holds three entries.
6. `CompanionScreen`: the `Tab` entry and its builder call.
7. `Dropzone.registerPayloads`: the one registration line.
8. Resources: `data/dropzone/dropzone/growth/`, the lang keys, the item tag, and (D6) the two items, their recipes, models, and textures.

Everything else, including every damage hook, is a listener inside `growth/` and disappears with the package. Two consequences to state plainly: switching `enabled` off keeps every saved pick, while deleting the code drops the `Growth` tag the next time each companion saves, and picks are then gone for good.

---

## 4. Data contract (format 1)

### 4.1 Rules

```json
{
  "format": 1,
  "enabled": true,
  "max_level": 50,
  "orb_share": 0.5,
  "orb_share_radius": 32,
  "max_damage_reduction": 0.6
}
```

| Field | Meaning |
| --- | --- |
| `format` | Required integer. A value above what the running core supports disables growth and logs an error. |
| `enabled` | Master switch. False hides the tab, stops experience, and stops every effect; saved state is untouched. |
| `max_level` | Combat level cap. The experience curve is the vanilla one, fixed in code (`GrowthLevels`): total XP for level L is L squared plus 6L up to 16, 2.5 L squared minus 40.5 L plus 360 up to 31, and 4.5 L squared minus 162.5 L plus 2220 beyond. Level 25 is 910 XP; level 50 is 5345. |
| `orb_share`, `orb_share_radius` | Used by D1. |
| `max_damage_reduction` | The cap on the summed `damage_taken` reductions (section 6.3). |
| `max_damage_bonus` | The cap on the summed `damage_dealt` bonuses, marks included; 1.0 means talents can at most double a hit. Optional, default 1.0 (added 2026-12-24). |

### 4.2 Perk and tree

```json
{
  "format": 1,
  "icon": "minecraft:golden_apple",
  "requires_mod": "irons_spellbooks",
  "effects": [
    { "type": "dropzone:damage_dealt", "bonus": 0.25, "when": { "self_health_below": 0.5 } },
    { "type": "dropzone:damage_taken", "reduction": 0.15, "when": { "self_health_below": 0.5 } }
  ]
}
```

A tree file lists tracks, each with a `meter` (`combat_level` or `bond`) and an ordered list of tiers. A tier has an `unlock` (a level for Combat, a `RelationshipTier` name for Heart, so rebalancing the relationship thresholds carries over) and a list of slots. A slot has a `lane` (`all`, `melee`, `ranged`, `magic`), an optional `group` label (a theme such as `hunt`), and exactly two options. An option is an object, `{ "perk": "ns:id" }`, and may carry an `offer`: `{ "item_tag": "...", "riddle": "<lang key>" }`, the Life bond gate. A tier with one `all` slot is a shared tier; a tier with three lane slots is a split tier; a tier with several `all` slots (tier V) is a themed tier, and a tier may not mix `all` and lane slots. A tier may be `secret`, hidden until the tier before it is picked, but not the first tier of a track.

The shape Growth M1 reads: `{ "format": 1, "tracks": [ { "id": "combat", "meter": "combat_level", "tiers": [ { "unlock": 5, "secret": false, "slots": [ { "lane": "all", "group": "hunt", "options": [ { "perk": "dropzone:tough" }, { "perk": "dropzone:fierce" } ] } ] } ] } ] }`. A tier is numbered by its 0-based index in its track; that index is what a companion stores. An `unlock` is an integer of at least 1 on a `combat_level` track and a tier name (`friend`, `close`, `bonded`) on a `bond` track.

Lanes are named predicates in code that read the existing `CombatProfile`: `melee` (the profile fights in melee), `ranged` (`fightsFromRange`), `magic` (`castsSpells`). Hybrids (Paladin, Mystic Knight, Adaptive) therefore get two active lanes, and choosing in one lane locks the others at that tier.

### 4.3 Effect types

The vocabulary is closed in format 1. A "strength" is the one number Mastery scales; every other parameter is fixed.

| Type | Parameters (strength first) | Does | Hook |
| --- | --- | --- | --- |
| `attribute` | `amount`, `attribute`, `operation`, optional `when.near_owner` | A transient attribute modifier. `attack_damage` is rejected (section 6.3). | apply and sweep on compile |
| `damage_dealt` | `bonus` (a fraction, additive), `when`, optional `per_enemy_within {radius, max}`, optional `level_scale {after, cap}` | More damage on the companion's hits. | `LivingIncomingDamageEvent` |
| `damage_taken` | `reduction`, `when`, optional `damage_tag` | Less damage on the companion. | `LivingDamageEvent.Pre` |
| `heal_on_hit` | `fraction` of damage dealt | Heals the attacker. | `LivingDamageEvent.Post` |
| `survive_lethal` | `leave_health`, `cooldown_ticks` | A blow that would drop the companion leaves it at `leave_health`. | `LivingDamageEvent.Pre`, lowest priority |
| `streak` | `bonus`, `hits`, `window_ticks`, `duration_ticks` | Landed hits inside a window grant a timed damage bonus. | count on `LivingDamageEvent.Post`, apply on `LivingIncomingDamageEvent` |
| `kill_stacks` | `bonus` per stack, `max_stacks`, `duration_ticks` | Each kill adds a stack of damage bonus. | `LivingDeathEvent` |
| `owner_hurt_window` | `owner_below`, `duration_ticks`, `cooldown_ticks`, nested `effects` | While the owner is below the health fraction, the nested effects hold. | per-companion tick |
| `regen` | `hearts`, `interval_ticks`, `when` | Timed healing. | per-companion tick |
| `arrow` | `speed_multiplier`, `pierce_level` | Faster or piercing arrows. | the `launchSpeed` line and an arrow join listener |
| `bow_interval` | `min_attack_interval` | Shortens the bow goal's cooldown. | the goal's `start` |
| `target_mark` | `bonus`, `duration_ticks` | A target the carrier hit takes more damage from every companion of the same owner, the carrier included. | mark on `LivingDamageEvent.Post`, apply on `LivingIncomingDamageEvent` |
| `aura_damage_taken` | `reduction`, `radius` | The carrier and every same-owner companion within the radius take less damage. | `LivingDamageEvent.Pre` |
| `dialogue_weight` | topic weights | Talks more. No shipped perk uses it since Cheerful became Eager (2026-12-19); the effect stays supported for datapacks and addons. | the existing dialogue pipeline |
| `mastery` | `factor` | Multiplies the strength of every effect on perks picked in tiers I to IV. | compile |

Conditions in `when` (all must hold): `self_health_below` (a fraction), `target_max_health_at_least`, `first_hit_on_target` (the target is recorded on `Post`, so a hit that was rejected does not count), `near_owner` (a radius), `out_of_combat`. Unknown condition keys fail validation for that perk, not silently.

### 4.4 Validation

An invalid file never crashes loading, and nothing is ever deleted from a saved companion:

- Unknown keys are ignored. An unknown effect type, an unknown condition key, a non-finite number, an `attack_damage` attribute, or an attribute effect without a resource id, an `operation` and an `amount` is logged with the id and the entry index; the perk is skipped and the rest load. A perk that sits in no loaded tree is only a warning: it still loads, since an addon may add its tree later.
- Whether an attribute id exists is not checked while loading, because a mod's attribute (Iron's) may legitimately be absent; Growth M2 checks it when it compiles a pick, and an unknown one makes that effect inert.
- A tree is rejected, with its id logged, if a tier unlocks before the tier above it (equal unlocks are allowed, which is how the Vow tier shares Bonded's 700), a slot does not hold exactly two options, a perk appears twice, a lane name is unknown, shared and lane slots are mixed in one tier, or a lane repeats in one tier. A tree that names a perk no file defines is kept and warned about, and the option is inert (G1).
- Rules are validated as a unit: an unsupported `format`, a missing `dropzone:default` rules file, or a number out of range disables growth and logs an error, so a broken file never leaves a half-working system.
- A perk whose `requires_mod` is absent loads but is marked unavailable: the tree shows it greyed with the reason, and its picks stay saved and inert.
- A tree id longer than 64 characters is skipped, since it could be neither stored nor sent.

---

## 5. The perk list

Every number is a placeholder to tune by playing; none has been measured. "Cost" is the build cost: **A** attribute only; **B** damage-event check; **C** timer or scan; **D** needs an edit to existing code.

**Combat, shared tiers**

| Tier | Perk | Effects | Cost |
| --- | --- | --- | --- |
| I (level 5) | Tough | `attribute` max health +4 | A |
| | Fierce | `damage_dealt` +10% | B |
| III (level 15) | Momentum | `streak`: three landed hits in 6 s, +15% damage for 5 s | B |
| | Ironhide | `damage_taken` 50% less, tag `dropzone:growth/hazard` (fire, lava, fall, drowning, explosion) | B |

**Combat, split tiers**

| Tier | Lane | Perk | Effects | Cost |
| --- | --- | --- | --- | --- |
| II (level 10) | Melee | Opening Strike | `damage_dealt` +50% when `first_hit_on_target` | B |
| | | Steady Footing | `attribute` knockback resistance +0.6 | A |
| | Ranged | Quick Draw | `bow_interval` 20 to 12 (measured: 40 ticks per arrow becomes 32, 20% faster) | D |
| | | Swift Arrows | `arrow` speed x1.3 | D |
| | Magic | Deep Well | `attribute` Iron's max mana +30% | A |
| | | Quick Study | `attribute` Iron's cast time reduction +20% | A |
| IV (level 20) | Melee | Bloodied | `damage_dealt` +25% and `damage_taken` 15% when below half health | B |
| | | Siphon | `heal_on_hit` 5% of damage dealt | B |
| | Ranged | Fleet Footed | `attribute` movement speed +20% | A |
| | | Piercing Arrows | `arrow` pierce level 1 | D (access transformer) |
| | Magic | Arcane Efficiency | `attribute` Iron's cooldown reduction +15% | A |
| | | Mana Surge | `attribute` Iron's spell power +15% | A |

**Combat, tier V (level 25), three themed pairs**

| Lane | Perk | Effects | Cost |
| --- | --- | --- | --- |
| Hunt | Giant Slayer | `damage_dealt` +25% when the target's max health is 40 or more | B |
| | Horde Breaker | `damage_dealt` +10% per enemy within 6 blocks, up to +30% | B |
| Party | Sunder | `target_mark` +10% for 5 s | C |
| | Warding Presence | `aura_damage_taken` 10% within 8 blocks | C |
| Legacy | Mastery | `mastery` x1.25 | compile |
| | Ascendant | `damage_dealt` +1% and `attribute` max health +1% per level past 25, to 50 (`level_scale`) | A |

**Heart**

| Tier (bond) | Perk | Effects | Cost |
| --- | --- | --- | --- |
| Friend (150) | Eager | `attribute` attack speed +10% (`add_multiplied_total`) when `near_owner` 10 | C |
| | Sturdy Bond | `attribute` armor +4 when `near_owner` 10 | C |
| Close (350) | Comfort | `regen` 1 heart per 20 s, out of combat, near owner | C |
| | Brave Heart | `damage_dealt` +10% when `near_owner` 10 | B |
| Bonded (700) | Rally | `owner_hurt_window` below half health, 8 s, once a minute: speed +30%, damage +15% | C |
| | Guardian's Resolve | `owner_hurt_window` below half health, 8 s, once a minute: `damage_taken` 25% | C |
| Vow (700, D10) | Endurance | `survive_lethal` leaves 2 hearts, once per 5 min | B |
| | Valor | `kill_stacks` +20% per kill for 5 s, up to 3 | B |
| Life bond (secret) | Spouse | `damage_taken` 15% when `near_owner` 10, plus the ceremony | B |
| | Sworn Friend | identical effects, other words and token | B |

Mastery's "all numbers go up by a quarter" is why strength is separate from every other parameter: it scales `bonus`, `reduction`, `amount`, `fraction`, `hearts`, and `speed_multiplier` and nothing else (durations, thresholds, and radii stay).

**The Life bond.** Each option has an item gate and a riddle. Spouse: a promise ring, riddle "Where the map's cross marks sand by the sea, / a heart is buried that beats for no one. / Set it in gold, and it will beat for two." Sworn Friend: an oath charm, riddle "Deep in the dark, a silent city sleeps. / Whatever is said there, an echo keeps. / Bring home a shard, and your oath will keep." The ring is crafted from a Heart of the Sea, a gold ingot, and a diamond; the charm from an Echo Shard, an amethyst shard, and a gold ingot (D6). Both items sit in swappable item tags in the mod's own namespace. Every companion accepts either vow, with no refusals; personality changes only the wording of the reply. The items are not equippable. Offering one moves it from the player's inventory to the companion, which keeps it in its growth state (an item stack, shown on the Growth tab). Only a Reset or a release drops it at the companion's feet (D4, D6, D12), so the player gets the item back and can offer it again; a companion that dies in the party keeps it. There is no limit of one Spouse or Sworn Friend per player (D7).

Benched ideas, not in format 1: Focus Fire, Hold Fast, Reprisal, Defiance, Battle Cry, Plunder, Aegis, Pack Tactics, Guardian's Pledge, Avenger, Coup de Grace, Duelist, Flanker, Bane (needs per-version undead tags), Bloodlust, Concussive, Finisher, Hamstring, Spiked, Pack Leader and Mentor (dead for an owner with one companion), Protege (needs a bonus-pick interface), and Cleave (replaced by Siphon because it duplicated Horde Breaker's crowd job and was the only perk needing new hit logic).

---

## 6. Runtime behavior

### 6.1 State and persistence

- `CompanionGrowth` holds a version, Combat XP (an int), the optional tree id override (empty means the default tree) and the picks as a map from track id to a map from tier index to a perk id string. The keepsake (an item stack, empty unless a Life bond is sworn; D6) is held beside it by `GrowthKeepsake`, also with the track and tier of the pick it backs, so the pure state class stays free of Minecraft types; both are saved under the one `Growth` tag (D2). Perk ids are stored as strings, never as indexes.
- **Rule G1: the stored ids are never rewritten by loading, reloading, syncing, validating, or falling back.** A perk or tree that is not currently loaded makes that pick inert; it comes back when the data does. Only an explicit pick, reset, release, or experience gain writes state.
- Combat level is derived from XP, never stored. The Heart meter is not stored either: it reads the owner's `RelationshipData.points` through `getRelationship`. If the owner changes, Heart picks stay, and new Heart picks need the new owner's bond; release is the exception for the Life bond (D12).
- State survives release (except the Life bond pick and the keepsake, D12), death recovery (`CompanionDeathRecoveryListener`), and dimension travel (`CompanionDimensionTravel` uses `changeDimension`); Growth M1 has acceptance tests for each.
- `/summon dropzone:companion ~ ~ ~ {Growth:{...}}` works because `readAdditionalSaveData` reads the key; this is the test route.

### 6.2 Compiling picks

`ActiveGrowth` is built from a companion's picks and the current definitions, and holds primitive arrays and small lists, so the hot damage path allocates nothing. It is rebuilt on entity load and join, on a pick or reset, when `GrowthRegistry.revision()` differs from the last applied (checked in the throttled tick, so `/reload` iterates no entities), and when `RelationshipTierChangeEvent` fires for the companion's owner. Mastery is applied in this step. Attribute effects are applied as **transient** modifiers with ids `dropzone:growth/<n>`, and a sweep removes every such id first, so a changed or removed perk cannot leave a stale modifier. Permanent modifiers would be saved into the entity and outlive the data. This is the mod's first use of `AttributeModifier`; the race spec uses the same ids convention and the same rules, so Races M2 and Growth M2 share the helper if both exist.

### 6.3 Damage composition

- **Dealt.** On `LivingIncomingDamageEvent`, when `event.getSource().getEntity()` is a companion with active growth, the companion's damage is multiplied by `1 + sum(bonuses that currently apply)`. Bonuses add; they do not compound. The melee path already sends `target.hurt(damageSources().mobAttack(this), damage)` with the companion as the causing entity. `LivingIncomingDamageEvent` fires at the top of `LivingEntity.hurt`, before the shield, helmet, and invulnerability-frame checks, so a hit that is then rejected still produces an Incoming event. Anything that counts hits (Momentum, Opening Strike's list of enemies already hit, Sunder's mark, Siphon) therefore reads `LivingDamageEvent.Post`, which fires only for damage that landed.
- **Taken.** On `LivingDamageEvent.Pre`, the same event the retreat half-damage uses, reductions add, are capped at `max_damage_reduction`, and multiply the damage as `1 - total`. The retreat half-damage multiplies on top; the two commute, so ordering between the listeners does not matter. `Pre` fires after armor, enchantment, and potion reductions and before absorption hearts are subtracted, so `survive_lethal` runs at the lowest priority and compares `damage - absorption` to current health, not the raw damage.
- **The attack damage attribute is never touched.** `CompanionEntity.pinBaseAttackDamage` keeps the base fixed and `attackDamageThisHit` reads the base value while a Hackers 'n Slashers animated hit is delivered, so an attribute modifier would apply to some hits and not others. This is why damage perks sit in the damage events. The race spec reaches the same conclusion and defers its own hit-site multiplier to Races M7 (D11).
- **Falls.** A companion that would die is revived at full health and teleported Home by `CompanionDeathRecoveryListener`. `survive_lethal` fires before that, so it spares the trip Home, not a life.
- **Arrows.** `performRangedAttack` solves the vertical launch angle for `launchSpeed`. Swift Arrows scales that variable, so the solution accounts for the real speed; scaling the arrow's velocity afterward in a join listener would overshoot. Piercing Arrows sets the pierce level in an arrow join listener (the arrow's owner is the companion).
- **Per-companion tick.** A listener on `EntityTickEvent.Post` for companions with active effects, staggered per companion by `tickCount`, once a second: owner health for `owner_hurt_window`, the `regen` timer, the `near_owner` distance cache, and the carrier list for `aura_damage_taken`. Nothing here runs when `enabled` is false or the companion has no timed effect.
- Cooldowns and marks (Endurance, Rally, Sunder) live in memory and are not saved; a world reload resets them. This is accepted.

### 6.4 Combat XP

Per D1: a listener on `PlayerXpEvent.PickupXp` (a cancellable event carrying the player and the orb, posted by `ExperienceOrb.playerTouch` before mending repairs and before the XP is given; `orb.getValue()` is the amount) adds `floor(orb value x orb_share)` to every tame companion of that player within `orb_share_radius`, caps at `max_level`'s total, and raises a "pick waiting" notice when a level crosses a tier. The notice reuses the chat bark pipeline rather than a new channel. XP is a server value; the client learns it through the state payload.

### 6.5 Picks, reset, payloads

All server-authoritative, each resolving the companion from the sender's level and verifying ownership, with string lengths bounded:

- `ChooseGrowthPerkPayload(entityId, trackId, tier, slotIndex)`: accepted only if growth is enabled, the tier is unlocked and has no pick, the previous tier is picked, the lane is active for the companion's profile, and the option is the slot's. For a Life bond option the server also finds one item of the option's tag in the sender's inventory and moves it to the companion's keepsake slot, only after every other check has passed. There is no cross-companion check (D7).
- `ResetGrowthPayload(entityId)`: clears every pick, drops the keepsake at the companion's feet if there is one, and keeps Combat XP (D4, D6); the confirm is client-side, the server just validates ownership.
- `GrowthStatePayload` (server to client) on request and after each change, to the owner who has the screen open. `GrowthDefinitionsPayload` (server to client) on login and after a reload, carrying tree structure and, per perk, its icon, lang key, and formatted values, so the client never needs the data pack.

### 6.6 UI

The Growth tab follows the mockup's structure (section 2): tall scrolling tree, tier numbers, lane columns for the split tiers, "The decision" line, cards with "Suits ...", a confirm step before an item is offered. Every text is a translation key (`AGENTS.md`). The tabs are a vertical nav rail (`buildNavRail`, 24 px rows with a 4 px gap, six rows today: 164 px; seven would need 192 px). Whether the seventh row fits at every supported GUI scale and canvas height (`e1bc6d2` made screens scale-independent, and `CanvasLayoutTest` already sweeps canvas sizes) is checked in Growth M4. The tab and the badge are hidden when growth is disabled or no tree is loaded.

---

## 7. Interactions with existing systems

| System | Interaction |
| --- | --- |
| Combat and Hackers 'n Slashers | Damage perks act in the damage events, never on the attack damage attribute. All four damage paths (melee, arrows, HnS animated hits, Iron's spells) reach `LivingEntity.hurt` with the companion as the causing entity (Appendix C; the HnS and Iron's results are from bytecode, not a run). |
| Retreat and kiting | The retreat half-damage composes as in 6.3. No perk changes any goal. Quick Draw changes only the bow goal's cooldown value. |
| Death recovery | See 6.3, Falls. |
| Relationship and gifts | Heart reads the owner's existing points and tiers; nothing here writes them (D5). `RelationshipTierChangeEvent` triggers recompile. |
| Iron's Spells | Magic perks are attribute effects by registry id; they need only `requires_mod`. The existing bridge already reads max mana, the cast-time attribute (through `getEffectiveCastTime`), and the cooldown attribute from the companion, so the four attribute perks take effect (Appendix C). |
| Curios and backpacks | No interaction. |
| Personality and dialogue | `dialogue_weight` plugs into the chat pipeline; the Life bond ceremony needs a new `AdventureEvent.Kind` (the enum holds PLACE, FALL, SCARE) and lines for each shipped personality, with fallback to the any-pool. |
| Races and unique companions | Section 8. |
| Release, recovery, dimension travel | Growth M1 tests. |
| `/reload` | Re-validates definitions and recompiles lazily through the revision counter. |
| Performance | See hard rules. `docs/PERFORMANCE_AUDIT.md` gains a Growth row once measured. |

---

## 8. Expansion: races, personalities, unique companions

The growth state holds only perk ids, so a source of perks does not need to be a tree slot:

- **Innate perks.** A free, always-on list of perk ids on a definition. A race definition gets an optional `growth_innate` field (Races M1 owns the file; Growth M6 adds the field). A personality definition can carry the same field, so an addon personality can define a unique companion's signature trait with one JSON entry. Innate perks use the same effect types and compile into `ActiveGrowth`. They sit in no tier, so Mastery does not scale them.
- **Tree override.** A race may name a different tree id; the default tree applies otherwise. The Growth tab draws whatever tree it is given, since tiers, lanes, and unlocks are data.
- **Addon content.** An addon is a datapack or code-free mod jar with perk and tree files and lang entries, with the same failure behavior as races (an invalid file is skipped and logged; a missing addon makes its picks inert under G1).

Format 1 reads and ignores `growth_innate` on races until Growth M6, matching how the race spec reserves `traits`.

---

## 9. Hard rules - read before every session on this feature

**Data and persistence**
- A new field gets its NBT read and write in the same change that adds it. An old save, a missing perk, or a changed tree degrades to an inert pick, never to a crash, and never rewrites an id (G1).

**Server authority**
- Growth state is server state. Payloads resolve the companion from the sender's level, verify ownership, bound string lengths, and validate again server-side. The client renders what the server sent.

**Class loading**
- `client/growth` is `Dist.CLIENT` only. `CompanionEntity` and other common code never reference it. Growth listeners that name a client type fail to load on a dedicated server (`RuntimeDistCleaner`).

**Content**
- No perk is hardcoded in Java. Display text is a translation key; no `Component.literal` for perk names, descriptions, or riddles.

**Scope of effects**
- A perk changes only the companion or other companions. No new goal, no change to the player, no use of the `attack_damage` attribute. A perk that cannot be written from the effect vocabulary becomes a new named effect type in `growth/effect`, reviewed as a unit.

**Performance**
- The damage hooks read precompiled arrays and allocate nothing beyond the event. The per-companion tick is staggered and runs about once a second. Nothing runs when growth is disabled. The target is an average cost under 0.01 ms per companion per tick, confirmed by measurement before the tab ships, using the same per-tick timing probe as the earlier companion AI cost check (0.01 to 0.13 ms per tick measured for the existing AI).

**Schema**
- Version every JSON file kind, tolerate unknown keys, never repurpose a field.

**Process**
- One milestone per session. No comments or Javadocs in code or configuration; update `docs/IMPLEMENTATION.md`, `docs/ARCHITECTURE.md`, and `docs/DEVELOPMENT.md` instead.

---

## 10. Milestone roadmap

**Growth M0 - Spike (no shipping code). DONE 2026-12-19; findings in Appendix C.** It answered six questions: (1) does the companion arrive as the causing entity for a melee hit, an arrow, an Iron's spell, and a Hackers 'n Slashers animated hit; (2) the order of the damage events, absorption, and the lethal-blow case for Endurance; (3) the real bow cycle; (4) the experience pickup event; (5) what Iron's attributes mean; (6) whether a seventh tab fits. Five are settled; the seventh-tab fit moves to Growth M4 because the tabs turned out to be a vertical rail. No perk was benched; Piercing Arrows gained an access transformer line.

**Growth M1 - Foundation.** Rules, perk, and tree codecs, `GrowthRegistry` with `revision()` and validation, `CompanionGrowth` with save, load, and G1, `GrowthLevels`, the entity field, a `/dropzone growth` debug command (grant XP, pick, clear, dump), the roster-style definitions payload. No effects, no UI.
Exit: JUnit for the codecs, validation, the level curve, and pick validation. GameTests: state round-trips a save and load; an unknown perk id is preserved and resolves once the perk appears; state survives release, dimension travel, and death recovery.

BUILT 2026-12-19, not committed. 61 JUnit tests and 14 GameTests (`GrowthGameTests`) pin it, and the full GameTest suite passed (916 of 916); see the Growth M1 section of `docs/IMPLEMENTATION.md`. What Growth M1 deliberately leaves out: the keepsake field (an additive NBT key arriving in Growth M5 with the Life bond), the call in `CompanionEntity.release()` that clears the Life bond pick (also Growth M5, since no Life bond pick can exist before the Heart UI), every effect, and every screen. In Growth M1 a released companion keeps every pick and all Combat XP.

**Growth M2 - Effects.** `ActiveGrowth`, the effect types in the catalog, the transient-modifier helper, every listener, the arrow and bow edits, the removal-seam list verified.
Exit: JUnit for damage composition (additive bonuses, the cap, the retreat multiplier), Mastery scaling, and the pick-to-active compile. GameTests per effect type with a recorded `LivingIncomingDamageEvent` (the pattern the existing tests use): a dealt bonus, a taken reduction, Siphon healing, Endurance firing once and then cooling down, Momentum counting inside and outside its window, Sunder across two companions, an attribute applied and swept on clear, and a reload that removes a perk.

BUILT 2026-12-19, not committed. 54 new JUnit tests and 31 GameTests (`GrowthEffectGameTests`) pin it, and the full GameTest suite passed (962 of 962); see the Growth M2 section of `docs/IMPLEMENTATION.md`. Where it differs from the text above: the aura carriers are found through a registry of carrier entity ids per owner that the compile maintains, not a list rebuilt by the tick; `near_owner` distances are measured when needed instead of cached; the `when` keys are restricted per effect type (a key an effect cannot use is a validation problem); an owner window holds only attribute and damage effects; Mastery's reach is tier index 0 to 3 of any track and scales `arrow.speed_multiplier` on its excess over 1; and two seams were added to the removal list, the chattiness weight in the dialogue code and the load-time compile in `readAdditionalSaveData`, which also sets the saved `Health` again because a transient max-health modifier is applied after vanilla has clamped it.

**Growth M3 - Combat XP.** The experience share (D1), caps, pick-waiting notices, the level display value.
Exit: JUnit for the share arithmetic; GameTests: an orb pickup within and outside the radius, the cap, and a disabled switch.

BUILT 2026-12-19, not committed. 25 new JUnit tests and 10 GameTests (`GrowthXpGameTests`) pin it, and the full GameTest suite passed (972 of 972); see the Growth M3 section of `docs/IMPLEMENTATION.md`. Where it differs from the text above: the notice is a bark pool (`event.growth_pick_waiting`, three lines per personality under the `any` tier) spoken through `speakLine`, skipping the chattiness roll and the bark throttle, and only for Combat tiers; the "level display value" is the pure `CombatProgress` record and the "picks waiting" badge value is `PicksWaiting.count`, both read by the debug command until Growth M4 sends them in the state payload; `addCombatXp` returns a `CombatXpAward` rather than the new total. The floor on each orb makes the orb economy about 455 zombie kills to level 25 instead of 365.

**Growth M4 - The tab.** `GrowthStatePayload`, the choose and reset payloads with server validation, the tab, the tree widget, the cards, the badge, lang keys.
Exit: GameTests: each payload rejects a non-owner, a locked tier, a wrong lane, a second pick, and an over-long string. Manual `runClient` and a dedicated-server join: pick, reset, a lane greyed by profile, scrolling at several GUI scales.

BUILT 2026-12-19, not committed. 20 new JUnit tests and 14 GameTests (`GrowthTabGameTests`) pin it, and the full GameTest suite passed (986 of 986); see the Growth M4 section of `docs/IMPLEMENTATION.md`. The window has not been opened in a live game. Where it differs from the text above: the tree is an accordion of tier rows inside the existing scrolling card, not a two-column tree with drag scrolling, because the side-by-side drawing does not fit the smallest canvas; the choose payload carries an option index as well as the slot; the state payload carries raw experience and bond points and the client derives the level, the bar and the tree states itself; the server replies to a pick, a reset and a request instead of pushing on every experience gain, and the open screen polls every 40 ticks; the definitions payload carries each perk's required mod and its formatted values, with the text in `dropzone.growth.perk.<path>.name`, `.description` and `.suits`; an option that carries an offer is refused by `GrowthRequests` until Growth M5; Reset does not yet hand back a keepsake because none exists; and a pick has no confirm, since the reset is free. The accordion was replaced the same day by a node tree (square item icons, lane columns, connector lines, Combat and Heart side by side where the card is wide enough and stacked where it is not, the decision opening inline under the clicked row instead of docked below a scrolling tree); see "Growth tab as a node tree" in `docs/IMPLEMENTATION.md`.

**Growth M5 - Heart and the Life bond.** The Heart track, the secret tier, the two tokens, recipes and tags, riddle cards, the confirm step, the keepsake (stored on the companion, shown on the tab), the ceremony (a new `AdventureEvent.Kind` and lines), and the drop on reset and release (D12).
Before it: the slow passive bond gain from D5 (`docs/passive-bond-spec.md`), built as its own small slice, so the Heart track is reachable.
Exit: GameTests: a Heart tier opens at its bond tier; a vow is required before the secret tier appears; the offer moves exactly one item into the keepsake and leaves the player's other items alone; Reset drops the keepsake and clears every pick while keeping Combat XP; release drops it and clears the Life bond pick; a death the recovery listener handles leaves it on the companion; a dropped keepsake can be offered again; a raw item without the tag is ignored; two different companions of one player can both be Spouse (D7).

BUILT 2026-12-19, not committed. 11 new JUnit tests and 22 new GameTests (`GrowthLifeBondGameTests` and two in `ConversationGameTests`) pin it, and the full GameTest suite passed (1008 of 1008); see the Growth M5 section of `docs/IMPLEMENTATION.md`. The offer cards and the ceremony have not been seen in a live game. Where it differs from the text above: the Heart track needed no new code (it was built with Growth M1 to M4), so the work was the secret tier; the keepsake is held by `GrowthKeepsake` beside `CompanionGrowth`, not inside it, and records the track and tier of the pick it backs; the offer is a confirm button on the card (two clicks) shown only while the player carries an item of the option's tag, and a missing item answers on the action bar and changes nothing; the ceremony is particles, two sounds, a gold chat line, the companion's bark and a new `VOW` adventure that other companions retell through a new `RECAP_VOW` topic, with lines in all ten personalities; a dropped keepsake is marked in its item entity's data so that companions, which collect ground items, never swallow it; release clears the pick the keepsake backs and any pick whose option the tree gives an offer, so a debug pick is cleared too; the two textures are placeholders for the maintainer's art; and `GrowthTreeView.OFFERS_AVAILABLE` was removed.

**Growth M6 - Sources.** `growth_innate` on race and personality definitions, the tree override on races, an example addon with one perk and one innate trait.
Exit: GameTests: an innate perk applies with no pick; an addon removal makes it inert and preserves the record.

---

## 11. Risks and open questions

- **Hit coverage.** Melee and arrows were confirmed by a run; HnS animated hits and Iron's spells by bytecode only. The HnS path is exercised by the existing animated-swing test when HnS is present; an Iron's spell run should be added to Growth M2's GameTests (it needs the Iron's pass of the GameTest wrapper).
- **Balance.** Every number is a guess. Additive bonuses and the reduction cap keep any combination bounded, but only play shows whether picks feel like a decision. The data layout makes tuning cheap.
- **Orb economy.** At 50% share, level 25 needs 1820 XP of orbs near the companion, roughly 365 zombie kills if the half were exact; with the floor on each orb (a 5-point zombie orb gives 2) it is about 455. That is a guess about pace.
- **Heart pace.** With gifts as the only source, Bonded takes about 35 loved gifts. D5 adds a slow passive gain before Growth M5 (12 points per 20-minute window while following, about 19 hours of play to Bonded by time alone); it is the thing that sets how long the Heart track takes.
- **First use of `AttributeModifier`.** No pattern exists in the mod; the transient-only and sweep rules are the safeguard.
- **The keepsake lives in saved state.** Reset and release drop it, and death does not touch it, but an entity that really dies or is removed takes the item with it: damage that bypasses invulnerability (the void, `/kill`) skips `CompanionDeathRecoveryListener`, and a discard from a command or another mod skips the death event. Accepted; a drop on those paths would be one `LivingDropsEvent` listener inside `growth/` if it is ever wanted. With D7 dropped there is no server-wide record; item rarity is the only limit on Spouses and Sworn Friends.
- **Dialogue cost.** The ceremony and the bark lines are content work across ten personalities.
- **Quick Draw edits the goal.** One value in `start`, but the goal is shared; the change is guarded by the same switch.

---

## 12. Documentation and tracking obligations

When milestones land: `docs/ARCHITECTURE.md` (package map, state storage, extension seams), `docs/IMPLEMENTATION.md` (a Growth section per milestone), `docs/DEVELOPMENT.md` (the manual matrix above), `README.md` (feature status), `src/main/resources/assets/dropzone/lang/en_us.json`, `docs/index.html` (dev log), and a routing row in `AGENTS.md` once this spec is accepted.

Tracking: `AGENTS.md` asks for one discoverable GitHub issue per deliberate incomplete feature. None exists yet for growth. Proposed: one issue for the growth system linking this document, then one per milestone as each starts.

---

## Appendix A - Facts checked in the repository (2026-12-19)

- `CompanionRetreatDamageListener` subscribes to `LivingDamageEvent.Pre` with `@EventBusSubscriber(modid = Dropzone.MODID)` and calls `setNewDamage`. `AnimalCopyListener` and the GameTests use `LivingIncomingDamageEvent`.
- `CompanionEntity` melee: `target.hurt(this.damageSources().mobAttack(this), damage)` (about line 2687), after `EnchantmentHelper.modifyDamage`, a crit multiplier, and the Hackers 'n Slashers riposte multiplier.
- `BASE_ATTACK_DAMAGE` 4.0 is re-pinned by `pinBaseAttackDamage`; `attackDamageThisHit` returns the base value while an animated hit is delivered.
- `performRangedAttack` (line 3257) builds the arrow with `ProjectileUtil.getMobArrow`, sets `launchSpeed = velocity * 3.0F`, solves the vertical component, and calls `arrow.shoot(dx, vertical, dz, launchSpeed, 1.0F)`. `CompanionRangedAttackGoal` extends vanilla `RangedBowAttackGoal` and passes interval 20 and radius 50 to `super`.
- `RelationshipTier`: STRANGER 0, ACQUAINTANCE 50, FRIEND 150, CLOSE 350, BONDED 700. `adjustRelationshipPoints` (line 3344) posts `RelationshipTierChangeEvent`; gifts are its only gameplay caller. Points are unbounded above.
- Relationships are a per-player map on the companion, saved under `Relationships`.
- No code collects experience orbs. No `AttributeModifier` use exists in `src/main`. Configs are client-only (`ChatDisplayConfig`, `HealthBarConfig`, registered in `Dropzone`).
- `CompanionDeathRecoveryListener` cancels a tame companion's death (except bypass-invulnerability damage), restores full health, clears the target, and sends it Home through `CompanionDimensionTravel`, which uses `changeDimension`.
- `CompanionScreen.Tab` has six entries: Behavior, Inventory, Home Base, Work, Customize, Info.
- `AdventureEvent.Kind` holds PLACE, FALL, SCARE.
- `PersonalityRegistry` is the loader pattern; personality files live in `data/dropzone/personality/`.

## Appendix B - Item sources in vanilla 1.21.1 (read from the server resources jar)

- Heart of the Sea: only in `chests/buried_treasure`, one per chest. Buried treasure maps come from `chests/shipwreck_map`, `chests/underwater_ruin_small`, and `chests/underwater_ruin_big`.
- Echo Shard: `chests/ancient_city`.
- Not used because they are common or 1.21-only: Enchanted Golden Apple (eight chest tables), Heavy Core, Trial Keys, Ominous Bottle, Breeze Rod, Wind Charge, Mace. Heart and Friend Pottery Sherds appear only in the Trail Ruins rare archaeology table and stay an alternative token.

## Appendix C - Growth M0 spike findings (2026-12-19)

Method: the decompiled NeoForge 21.1.248 source, `javap` on the Iron's Spells 3.16.3 and Hackers 'n Slashers 2.0-beta3 jars, the existing integration code, and six throwaway GameTests added to the full suite. The full suite then reported 907 tests complete in 1.3 minutes with no failures, and the throwaway tests were deleted (nothing from the spike is in the repository). "Run" means a GameTest observed it; "read" means source or bytecode only.

| Question | Answer | How known |
| --- | --- | --- |
| Causing entity, melee | The companion. `doHurtTarget` sent one hit through Incoming, Pre, Post in that order. | run |
| Causing entity, arrows | The companion is the causing entity and the arrow is the direct entity (`damageSources().arrow(arrow, owner)`). | run, and read |
| Causing entity, Hackers 'n Slashers | HnS's delayed attack calls `Mob.doHurtTarget` on the attacker, which is the companion's own override, so it sends the same `mobAttack(this)` source. The existing test `animatedSwingsDoNotCompoundTheCompanionsAttackDamage` already records the companion as causing entity for animated hits when HnS is present (it passes trivially without HnS, as in the default run). | read |
| Causing entity, Iron's spells | `SpellDamageSource` is a `DamageSource` built with the caster as the causing entity and applied through `LivingEntity.hurt`. | read |
| Event order | `hurt` fires Incoming first, before the shield, helmet, and invulnerability-frame checks. Then `actuallyHurt` applies armor, then enchantment and potion reductions, fires Pre, subtracts absorption hearts, sets health, and fires Post. A second hit in the same tick as the first fired Incoming only: no Pre, no Post, and `doHurtTarget` returned false (invulnerable time 20). So counters must read Post. | run for the order and the rejected hit; absorption position read (the test could not set absorption, because 1.21.1 clamps it to the max-absorption attribute, which is 0) |
| Armor before Pre | A 10-damage hit on a companion in a diamond chestplate arrived at Pre as 8.4. | run |
| Endurance | A Pre listener at lowest priority that lowered a 93.6-damage blow on a 20-health companion to 16 left it at 4 health, alive, with no death event, so `CompanionDeathRecoveryListener` never ran. The real perk must compare `damage - absorption` to health. | run |
| Bow cycle | 40 ticks between arrows at interval 20; 32 at interval 12 (14 arrows against 11 in 440 ticks), so 20% faster. The vanilla goal draws for 20 ticks, then waits `attackIntervalMin`. `setMinAttackInterval` is public. | run, and read |
| Experience pickup | `PlayerXpEvent.PickupXp(player, orb)` exists, is cancellable, and is posted by `ExperienceOrb.playerTouch` before mending and before the XP is given. A mock player picking up a 7-value orb gave the event, `getOrb().getValue()` of 7, and a total of 0 to 7. | run |
| Attribute modifiers | A transient `ADD_MULTIPLIED_BASE` 0.2 on movement speed took it from 0.3 to 0.36; `removeModifier(id)` returned it to 0.3. A saved companion carried a permanent modifier and not the transient one. | run |
| Piercing | `AbstractArrow.setPierceLevel` is private in 1.21.1; the level is set only from the firing weapon's enchantments in the constructor. Piercing Arrows needs an access transformer line. | read |
| Iron's attributes | Iron's adds all five attributes to every entity type. Defaults: `max_mana` 100 (range 0 to 1,000,000); `mana_regen`, `spell_power`, `cooldown_reduction`, `cast_time_reduction` 1.0 (range -100 to 100). Cast time and cooldown are multiplied by 2 minus `softCap(value)`, where `softCap(v)` is `v` up to 1.5 and approaches 2 beyond it, shared with equipment. Continuous spells multiply by the raw value instead. The existing bridge reads max mana, `getEffectiveCastTime`, and the cooldown attribute from the companion. | read |
| Seventh tab | The tabs are a vertical nav rail, not a strip: 24 px rows, 4 px gaps. Six rows need 164 px, seven 192 px. Whether the panel is tall enough at every canvas size is not yet checked. | read; moved to Growth M4 |

Consequences already folded into the spec: counting perks read Post (4.3, 6.3); Endurance subtracts absorption (6.3); the removal seam gains an access transformer line and a `start()` override (3.4); Iron's perks use `add_value` on the 1.0-base attributes and `add_multiplied_base` on `max_mana`; continuous-spell Quick Study makes the channel longer instead of shorter, which is worth a look when the Magic lane is built.
