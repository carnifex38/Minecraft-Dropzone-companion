# Companion Mod — Chat, Relationship & Behavior System (v2)

Design brief for Claude Code. NeoForge/Fabric Minecraft companion mod with existing companion
entities and AI behaviors. This is the full system: personality, relationship, gifting, event
memory, chat conversation, voice-commanded behavior control, and a custom speech bubble UI.

**Design principle running through all of it: every subsystem below is built to be added to
later without rework.** Personality content is data, not code. Dialogue triggers are a stable,
namespaced key contract. New personalities, new intents, new bark triggers, and new bubble
styles should all be things you can add without touching the systems that came before them.
This is called out again in specific sections below where it matters most.

---

## 1. Personality Archetypes

Personality is fully data-driven (JSON) — a personality file is content, never Java. Each file
defines: id, display name, dialogue pools (keyed by trigger + relationship tier), gift affinity
tags, preference data (favorite food/activity/biome), compatible/rival personality lists, and an
"obsession hook" (the one thing that archetype cares most about — a cheap filter for which
events/gifts it reacts strongly to).

**Roster:**

- **Fierce Guardian** — tomboy warrior. Blunt, competitive, physically affectionate but verbally
  awkward about it. Shows care through action. Obsession hook: strength/competition.
- **Bashful Bloomer** — timid, works up courage over time. Growth arc is a visible personality
  shift (fewer hedges, more initiative, eventual unprompted jokes) — a discrete "breakthrough"
  milestone event rather than a smooth gradient.
- **The Rational One** — analytical, unflustered, plain-spoken. Rare, weighty compliments.
  Affection shows as investment in your efficiency/survival. Obsession hook: efficiency.
- **Zealous Crusader** — stoic/dutiful surface, exaggerated enthusiasm for danger framed as
  honor. Comedic bark source; steadfastly loyal underneath.
- **Arcane Prodigy** — obsessive specialist fixated on one signature thing. Theatrical delivery.
  Relationship growth unlocks more signature-thing lore.
- **Reluctant Pragmatist** — the "normal one." Sarcastic, narrates how ridiculous the others are
  being (built-in commentary track for banter). Drops sarcasm for sincerity when it counts.
- **Quiet Devotee** — reserved, quietly competent, self-deprecating early, flustered by praise.
  Growth arc is becoming comfortable voicing opinions/initiating.
- **Knight** — formal, duty/oath-coded language. Growth arc is loosening into casual speech.
- **Adventurer** — treats everything as a story to tell later. High chattiness; naturally drives
  the memory-callback system.
- **Drill Instructor / Hardass** — critical by default; praise is rare and earned.

Contrast pairing (Rational One + Zealous Crusader, Pragmatist + Prodigy) does most of the banter
work for free. Define each personality's stance on three axes — earnestness, danger-seeking,
sentimentality — and derive plausible banter from mismatches instead of scripting every pair.

**Expandability note:** adding personality #11 later should mean writing one new JSON file
against the existing schema — nothing else in this list should need to change.

---

## 2. Relationship System

- Points → tiers: Stranger → Acquaintance → Friend → Close → Bonded.
- Tier-change is its own hookable event (for tier-up barks).
- Tier changes **delivery** of a line, not just which lines unlock — same content, curter at low
  tier, warmer/nicknamed at high tier. Reused everywhere; get this pattern right early.
- Bashful Bloomer uses a threshold/breakthrough model instead of the smooth gradient.
- Threshold-counter logic should be generic/reusable — reused for death count, gift count, fights
  survived together, etc.

---

## 3. Gifting

- Affinity by category tag (weapons, food, flowers, books, tools, shiny/rare), not per-item.
- Loved / Liked / Neutral / Disliked / Hated → point deltas. Always a neutral fallback for
  untagged items.
- Same tag approach reused for preference-question answers in chat (§6).

---

## 4. Event Barks & Memory Callbacks

- Reactive barks: cooldown-gated, personality-weighted, fired on game events (ore found, mob
  encounter, day/night change, death/respawn).
- Capped rolling memory log (~10–20 entries), persisted per companion.
- Delayed callbacks: periodic (not per-tick) weighted check surfaces a past memory entry within
  a "not instant, not stale" time window. Adventurer's callback chance should be much higher than
  Imperious-type archetypes.
- Death tracking rides this same pipeline: immediate respawn bark, later callback, and a
  cumulative death-count threshold comment using the tier-threshold pattern from §2. Optionally
  nudges relationship points depending on personality (worry vs. carelessness penalty).

---

## 5. Chat Conversation System

Rule-based, no real NLP. Chat messages near a companion match to an intent; intents route to one
of three backends — keep these distinct:

**5a. Social/opinion intents → dialogue pool.** Greetings, compliments, "how do you feel," "what
do you want to eat/do." Pure personality-flavored canned content from the same dialogue-pool
system as barks/gifts. Preference questions pull from the §3 preference dataset instead of one
fixed line.

**5b. World-state query intents → real lookup, dialogue-wrapped.** "Have you seen any ore,"
"where's the nearest town." Backed by a capped/throttled observation log (blocks actually
witnessed recently) and a query against existing POI/waypoint data. Dialogue layer wraps the
real result in personality voice — it never invents the answer.

**5c. Action/command intents → real behavior state change.** "Follow me," "change combat
stance," "go home." Routes into the companion's *existing* AI goal system — toggle a follow
goal, set a stance value combat AI already reads, trigger pathfind-home — reusing whatever
mechanism already exists (right-click menu, GUI) rather than a second command system. Every
command produces two effects: the real state change, plus a personality-flavored acknowledgment
bark. Needs a fallback for invalid states ("go home" with no home set).

**Shared across 5a–5c:**
- Normalize input (lowercase, strip punctuation/control chars, cap length) before matching;
  treat chat text as untrusted.
- Always a fallback/"didn't understand" response.
- Rate-limit chat-triggered interactions (points, barks, command execution) same as event barks.
- Conversation state: short-lived "awaiting reply to X" tracking so a follow-up reads in context
  instead of a fresh match every time.
- Named addressing: if the message names one of the player's own companions — its current custom
  name, matched the same normalized way as everything else in this list — that companion alone is
  the addressee, and no other nearby companion responds. This is the primary way multiple
  companions avoid answering the same line at once, and takes priority over the multi-companion
  matching below. Two owned companions sharing the exact same name is a known edge case with no
  chosen resolution yet (nearest-of-the-matching-name is the obvious default, not decided).
- Multi-companion chat (no name given): match intent against all nearby companions, use
  compatibility/rivalry data to decide who answers or chimes in — this is banter (§6) triggered by
  chat instead of proximity.

**Expandability note:** new intents are new trigger keys plus (for 5b/5c) a new handler function
registered against that key — the matcher, normalization, rate-limiting, and conversation-state
layers don't change when you add one.

---

## 6. Companion-to-Companion Banter

Proximity or chat-triggered; checks each personality's compatibility matrix (friendly/rival/
neutral); reuses the existing dialogue-pool/tier pipeline. Cooldown-gated; never an all-pairs
distance check every tick (see §8).

**Concrete trigger conditions** (added post-roadmap, once the proximity dialogue-broadcast work in
§4/§7's own delivery mechanism made "another companion can hear this" a real, working concept
rather than a hypothetical - see IMPLEMENTATION.md's dialogue-broadcast section):

- **Combat reaction**: when a fight breaks out nearby, other owned companions in range react -
  some or most of them getting verbally (and, per existing combat AI, physically) involved, not
  just the one directly under attack.
- **Witnessed defeat/recovery**: today, only the companion that was defeated comments on its own
  recovery (`event.respawn`, milestone 5). A nearby companion-mate that *witnesses* another
  companion get defeated and recover should get its own reaction - and the reaction should
  distinguish "recovered right here in the field" from "got sent all the way back home," since
  those are different outcomes worth different reactions, not the same line either way.
- **Small talk between two companions**: two companions belonging to the same player, both
  nearby (e.g. both in Follow mode), can have a short back-and-forth exchange with *each other*
  rather than with the player - the banter case §6 already names, now with an explicit trigger
  (mutual proximity while both following) rather than left abstract.

All three ride the same foundation: a compatibility matrix between personalities gates whether/how
two companions react to each other at all, and the existing dialogue-pool/tier pipeline delivers
the actual lines once that gate passes, per this section's own opening principle.

**Status: milestone 9 is complete - all three trigger conditions are implemented** (see
IMPLEMENTATION.md's two "milestone 9" sections) - the compatibility matrix (derived from three
per-personality axes, earnestness/danger-seeking/sentimentality, exactly as §1 specifies, not a
hand-authored pairwise list) backs small talk between two nearby companions; combat reaction lets
an idle companion react when a nearby companion-mate enters combat; witnessed defeat/recovery lets
nearby companion-mates react to seeing another companion go down and come back, distinguishing
"recovered in the field" from "sent home." Live testing of small talk also surfaced two real bugs,
both fixed: sleeping companions still chattering, and banter firing during active combat.

---

## 7. Speech Bubble UI

A custom rendered dialogue bubble above the companion's head — pixel-styled box with a border and
a pointer tail, similar in spirit to the Stardew-style reference. This is purely a **presentation
layer** on top of §5/§4/§6 — it does not generate or select text, it only displays whatever line
the dialogue system already produced.

**Rendering approach**
- Render as a world-space billboard anchored above the entity's head (same general technique
  vanilla uses for name tags/boss bars) so it stays attached and faces the camera, rather than a
  flat screen-space overlay that would drift as the entity moves.
- Auto-size the box to the wrapped text; wrap at a fixed character width so long lines don't
  overflow.
- Fade in quickly, hold for a duration scaled to text length (longer lines stay up longer, within
  a min/max clamp), fade out — never a hard cut.
- If a new line comes in while one is showing, queue it rather than overlapping/interrupting, same
  discipline as your bark cooldowns.

**Visual style**
- Dark background panel with a light pixel-art border, small tail/pointer aimed at the
  companion's head, pixel-style font — matching the tone of the reference image. Keep the actual
  color palette and border art as swappable resources (texture files / a style config), not
  hardcoded draw calls, so re-skinning later is a texture swap, not a rendering rewrite.
- I can help design the actual bubble art (border texture, tail shape, palette) once you're ready
  for it — that's a visual asset task we can do separately from the engineering here.

**Multiplayer**
- Server decides *what* the companion says (per §5/§4 authority rules); the bubble is a
  client-side render of that line. No new authority concerns beyond what §8 already requires —
  the bubble never decides content, it only displays it.

**Expandability note:** because the bubble only renders whatever the dialogue system hands it,
adding new dialogue triggers, new personalities, or new command acknowledgments never touches
this rendering code. If you later want a different bubble style per personality (e.g. Zealous
Crusader's bubble has a jagged border), that's an addition to the style config, not a rewrite.

---

## 8. Player-Facing Configuration

Everything above should be controllable through the mod's config screen (NeoForge/Fabric config
API, whichever your mod already uses) — not just a `config.toml` players have to hand-edit.
This needs to be designed as a **layer that sits on top of every system above**, not bolted onto
each one individually, or you'll end up checking config flags in a dozen different places.

**Recommended approach: a single config-gate check at each trigger point**, not scattered
throughout the logic. Before any bark, callback, banter line, or command executes, it passes
through one central "is this enabled, and at what frequency" check — so adding a new toggle
later is one new config entry plus one new gate check at the point that feature already fires
from, not a hunt through multiple files.

**What should be adjustable:**
- **Global on/off** — a single master switch that silences the entire chat/bark/banter system
  (companions keep their existing AI behavior, just stop talking). This should short-circuit
  everything else in the config layer — if it's off, nothing downstream even needs to check its
  own settings.
- **Per-category toggles** — event barks, memory callbacks, companion-to-companion banter, chat
  question responses, command acknowledgments, and the speech bubble itself (a player might want
  dialogue in regular chat but no bubble overlay, or vice versa) each independently switchable.
- **Frequency sliders** — for anything cooldown/probability-based (barks, memory callbacks,
  banter), a multiplier or interval override rather than just on/off, so a player can turn things
  down without losing them entirely.
- **Per-personality mute** — worth considering once the full roster exists (§1/§11): letting a
  player quiet one specific companion without silencing all of them, since chattier archetypes
  (Adventurer) will naturally generate more lines than others.

**Design notes:**
- Config values are **client-side display preferences where possible** (bubble on/off, frequency
  of what a given player sees) versus **server-side gameplay values** (whether relationship
  points still accrue) — worth deciding per-setting which side owns it, since that affects
  whether it's per-player or server-wide. A reasonable default: things that only affect what's
  *displayed* to one player (bubble style, chat verbosity) are client config; anything that
  affects relationship state or gameplay is server config, per the server-authority rule in §9.
- Respect the config gate the same way you respect cooldowns — the check belongs at the same
  point in the pipeline as the cooldown/throttle check from §9, not as an afterthought wrapped
  around the whole feature.
- Because triggers are already namespaced keys (`bark.ore_found`, `cmd.follow`, etc. — §5/§9),
  the config schema can mirror that same key structure instead of inventing a separate naming
  scheme for settings.

**Expandability note:** since every new bark/intent/command already gets a namespaced key by
convention (§5, §9), a new config toggle for it is just registering that key with the central
gate — the config screen itself doesn't need new code per feature, only new entries.

---

## 9. Hard Rules — Read Before Every Claude Code Session

**Performance & Ticking**
- No full-logic work in `tick()` by default. Bark checks, memory scans, banter checks,
  observation logging, and bubble timers are all interval-gated and staggered per-entity — never
  all firing the same tick.
- No per-tick allocation; reuse fields, allocate only on the throttled interval.
- Bound every growing collection (memory log, observation log, bubble queue) — hard cap size,
  evict oldest first.

**Data & Persistence**
- New fields on relationship/companion data get NBT read/write in the same change that adds the
  field — never "add now, persist later."
- Old saves, modified personality files, or missing companion references degrade to sensible
  defaults, never crash.
- Personality content lives in data files, not Java. If a session wants to hardcode a line "just
  to get it working," stop and put it in the JSON instead.

**Multiplayer / Server Authority**
- Server is authoritative for all gameplay-affecting state (points, tier, dialogue selection,
  command effects). Client only renders what the server sends — this explicitly includes the
  speech bubble's text.
- Relationship/observation/memory data is per-player-per-companion; enforce this in lookups, not
  just the data model.

**Chat Input Handling**
- Sanitize/normalize before matching; cap input length; never let raw player text be interpreted
  as formatting codes, commands, or JSON elsewhere.
- Every intent-matching path needs a fallback response.
- Rate-limit chat-triggered interactions, including command execution.

**Schema & Compatibility**
- Version the personality JSON schema; tolerate unknown/missing keys.
- Dialogue trigger keys (`gift.friend.liked`, `ask.feelings`, `cmd.follow`, etc.) are a stable
  contract once content exists — don't rename them casually.

**Scope Discipline**
- One milestone per Claude Code session; split sessions that start expanding scope.
- Never build a second parallel system for something that already exists — chat dialogue routes
  through the existing pool/tier system, chat commands route through the existing AI goal system,
  the speech bubble routes through the existing dialogue output, config toggles route through one
  central gate (§8), not a new text source or a new settings mechanism per feature.
- Explicitly request tick-throttled/staggered implementations for anything ticking.

---

## 10. Milestone Roadmap

0. ✅ **Scaffolding** — persisted relationship data container (points, tier, memory log). Prove
   save/load round-trips. No behavior yet.
1. ✅ **Personality Data Schema** — JSON loader/registry; one personality; right-click prints a line
   to chat. Don't proceed until this works end to end.
2. ✅ **Relationship Core** — point gain/loss, tier thresholds, tier-change event hook.
3. ✅ **Canned Interactions** — right-click talk/pet pulling tier-appropriate lines. Validate tier
   changes delivery, not just unlocks.
4. ✅ **Gifting** — tag resolution, point deltas, reaction dialogue, neutral fallback.
5. ✅ **Event Barks** — 3–4 game events, cooldown-gated, personality-weighted. Death respawn bark +
   count increment belong here.
6. ✅ **Memory Callbacks** — timestamped log + periodic weighted surfacing. Death callback + death
   threshold comments belong here too.
7. ✅ **Chat Input:**
   - **7a** ✅ keyword/intent matcher with fallback pool, including named addressing to resolve which
     companion is being spoken to before matching what was said.
   - **7b** ✅ route social intents into the existing dialogue system.
   - **7c** ✅ input normalization/minimal typo-tolerance.
   - **7d** ✅ world-state query layer (observation log + POI lookup, dialogue-wrapped).
   - **7e** ✅ action/command intents routed to the existing AI goal system, paired acknowledgment
     bark, invalid-state fallback.

   7e shipped on its own (see IMPLEMENTATION.md's "milestone 7 slice 7e" section), after 9:
   `chat/ChatCommand` mirrors `ChatIntent`'s shape for follow/go-home/stance-change intents, each
   routed through an already-existing mechanism (`setMode`, `PendingCompanionCommandQueue`,
   `setStance`) plus a personality-voiced acknowledgment - almost no new engineering, since the
   real state changes already existed for the GUI and `/dropzone` commands. The invalid-state
   fallback ("go home," no home set) is resolved synchronously before touching the async command
   queue, so it can speak in personality voice instead of the queue's own plain system message.

   7d shipped last (see IMPLEMENTATION.md's "milestone 7 slice 7d" section), completing milestone
   7: `chat/ChatQuery` covers ore plus every `NotableStructure`/`NotableBiome` value, split into a
   personal-memory recall backend (truthful yes/no against what this companion has actually found -
   fixing a real latent bug on the way, where discovery was only marked when an unrelated ambient
   bark happened to fire) and a real-world locate backend wrapping vanilla's own nearest-structure/
   nearest-biome search, bounded well below vanilla's own op-command radius since it's reachable by
   anyone's ordinary chat. Milestone 7 (Chat Input) is now complete end to end.

   7a-7c shipped together as one pass (see IMPLEMENTATION.md's "milestone 7 (partial)" section):
   a new `chat/` package hooks NeoForge's `ServerChatEvent`, resolves named addressing (fuzzy,
   nearest-of-matching-name as the tie-break for the §5 amendment's own previously-open question),
   and routes two initial social intents (greeting, feelings) into the existing dialogue pools via
   `speakLine` directly. Fuzzy matching (a hand-written Levenshtein utility, tolerance scaling with
   word length) was pulled forward into this same pass at direct user request rather than left for
   later, so 7c shipped alongside 7a/7b rather than after. (7d and 7e shipped later, in the two
   paragraphs above - milestone 7 is complete.)
8. ✅ **Conversation State** — short-lived "awaiting reply" tracking.

   Shipped as "sticky addressee" (see IMPLEMENTATION.md's "milestone 8" section) - the one concrete
   reading of this one-line spec item that's buildable without inventing new companion-initiated
   dialogue or extending every existing intent/command/query to parse a topic-specific follow-up.
   `chat/ConversationState` remembers, per player, which companion they were last actually answered
   by; a short-lived window (30s) lets an unnamed follow-up keep going to that same companion instead
   of falling back to "nearest" - which could otherwise answer with a *different* companion the
   moment someone else is standing closer. Explicit naming always overrides it, and a sticky
   companion that's wandered out of the ordinary 16-block nearby range stops being eligible - it
   doesn't keep silently answering from off-screen.
9. ✅ **Companion-to-Companion Banter** — proximity/chat trigger + compatibility matrix.
10. ✅ **Speech Bubble UI** — world-space billboard renderer, text wrap/timing/queueing, base pixel
    style, swappable style config. Deliberately after chat/barks are working, since the bubble
    just needs a text source to render — build it against real output, not stubs.

    Shipped after the user supplied a reference screenshot ("Stardew-style") and confirmed a gold/tan
    palette direction from two mocked-up options (see IMPLEMENTATION.md's "milestone 10" section, and
    its follow-up "milestone 10 live fixes" section covering five rounds of real live-testing bugs and
    one still-open, for the full build). `client/speech/SpeechBubbleRenderer` extends this codebase's
    own existing world-space-billboard precedent (the `debugbark` overlay) with a real bordered panel -
    dark fill, a two-tone gold border, small corner accents, a tail pointing at the companion's head -
    drawn as plain colored quads via a dedicated `RenderType` (`COLOR_WRITE`, not the default
    `COLOR_DEPTH_WRITE`, so its own stacked layers can never depth-fight each other), not a texture, so
    the "swappable... not hardcoded" requirement is met by a small `BubbleStyle` data record the draw
    code reads from, not by needing a real texture asset. Text wraps via vanilla's own `Font.split`,
    box auto-sizes to the wrapped result, and a new `chat/ConversationState`-adjacent client cache
    (`ClientSpeechBubbleCache`) tracks per-companion fade-in/hold/fade-out timing (hold scaled to text
    length, clamped) and a
    small bounded queue so a fast run of lines never overlaps, matching the bark-cooldown discipline
    the spec asked for. Delivered over a new dedicated payload alongside (not replacing) the existing
    chat-message broadcast, sent to the exact same nearby-player audience via the companion's own
    `isWithinDialogueHearingRange` check, so the bubble and the chat line always agree on who sees
    them. Purely a client-side render of server-decided content, per §7's own multiplayer rule.
11. ✅ **Player Config Screen** — central config-gate check wired into every existing trigger point
    (barks, callbacks, banter, chat responses, command acks, bubble), master on/off, per-category
    toggles, frequency sliders, client/server value split per §8. Deliberately last among the
    "systems" milestones, same reasoning as the bubble — gate real triggers, not stubs, and every
    trigger point this needs to hook already exists by now.

    Shipped last, per the roadmap's own sequencing. A new `DialogueCategory` enum is the entire gate
    surface — every `speakLine`/`speakLineAtTier` call site now carries one, checked in exactly one
    place (`broadcastDialogueToNearbyPlayers`), matching this section's own "one central gate, not
    scattered flags" instruction. The client/server split landed exactly as this section's own
    "reasonable default" suggests: config values are entirely client-owned (a `ModConfigSpec`,
    `Type.CLIENT`), synced to a small per-player server-side cache on login and on every change,
    since a companion's dialogue reaches every nearby player, not just its owner, so "does this
    listener want to hear this" can only be answered per-listener, by the server, at delivery time.
    Reached the standard NeoForge way — Esc → Mods → Dropzone Companion → Config — not a new tab on
    the existing per-companion screen, since this is a player-wide preference. Frequency sliders
    landed on exactly the three categories this section calls "cooldown/probability-based" (barks,
    callbacks, banter); chat responses and command acknowledgments are on/off only, direct replies
    with no rate to tune. Per-personality mute (mentioned above as "worth considering") was not
    built — an optional future extension, not a gap. See IMPLEMENTATION.md's "milestone 11" section
    for the full build, including a genuinely hard-won NeoForge lesson about registering a config
    screen factory from common code versus client-only code.
12. ✅ **Scale to Full Roster** — remaining personality JSON files. Content work, not engineering.

    Shipped out of the roadmap's own suggested order - 12 before 11 - at the user's explicit choice
    ("let's make these, we can always add more later"), since it was lower-risk pure content next to
    11's real engineering. All nine remaining archetypes from this section's own roster were written
    against the exact schema `reluctant_pragmatist` already established - same 86 trigger keys, same
    five tiers each - with real, distinct axis values so the compatibility system this section
    describes (§1's "derive plausible banter from mismatches") finally has more than one data point to
    work with. See IMPLEMENTATION.md's "milestone 12" section for the full build, including two
    pre-existing GameTests that had been silently relying on there being only one personality to
    auto-assign, caught and fixed in the same pass. "Content work, not engineering" mostly held - the
    one real engineering surprise is documented there too.

**Sequencing principle:** one personality fully vertical through the whole pipeline before
adding more; the speech bubble and config screen go in once there's real dialogue/trigger traffic
for them to attach to; milestone 12 is pure writing once the pipeline is proven.

---

## Appendix A: Extended Environmental Triggers (structures, biomes, underground depth)

Added post-roadmap, by direct user request, once milestone 6 (Memory Callbacks) was live and it
became clear the same trigger → bark → memory-log → callback pipeline from §4 generalizes well
beyond the original four events. Not numbered into the milestone list above since it isn't part of
the original 12 - it's an open-ended extension, implemented one trigger family at a time, same as
the mob-defeated trigger and ore/mob recalled-detail work that came before it.

**Guiding principle, restated from the trigger-splitting decision itself:** a notable structure or
biome is its own namespaced trigger (`event.village_found`, `event.biome_desert_first`, etc.), not
a parameter on one generic trigger (`event.structure_found` + a `structure_type` field). A shared
template flattens personality flavor - the whole point of a Fierce Guardian reacting to a
stronghold differently in *kind*, not just in noun, from a Rational One is lost if both draw from
one interchangeable sentence shape. This is exactly the `event.ore_found`-vs-`event.item_found`
distinction already established.

### Structure triggers

One trigger per notable structure, each with its own tonal angle for content-writers to lean into:

| Trigger | Tone/angle |
|---|---|
| `event.village_found` | Warm, social - a place with people in it |
| `event.stronghold_found` | Ancient, ominous, weight of history |
| `event.temple_found` | Loot-tempting but trap-wary |
| `event.fortress_found` | Dread, nether-specific danger |
| `event.mineshaft_found` | Claustrophobic, decayed, cave-sound-adjacent |
| `event.ancient_city_found` | Hushed, tense, deep-dark-specific |
| `event.ocean_monument_found` | Isolating, underwater-specific |

**Engineering note (not yet built):** nothing in this codebase currently detects a nearby or
entered vanilla structure - this needs new detection logic, most likely a periodic, staggered
per-companion check against `StructureManager` (already used elsewhere in this mod, but only for
its own worldgen - `CompanionHousePiece`/`CompanionCampPiece` - never for reacting to vanilla
structures). This is genuinely new engineering, not just new content, unlike the trigger-splitting
decision itself which is content-only once detection exists.

### Biome triggers

Same principle applied to first-time biome entry - the personality's *reaction* is where the
character shows up, not the biome name:

- `event.biome_desert_first` - heat/isolation angle
- `event.biome_taiga_first` - cold/quiet angle
- `event.biome_jungle_first` - dense/disorienting angle
- `event.biome_mushroom_first` - "this is genuinely strange" angle
- `event.biome_deep_dark_adjacent` - dread angle

**Decided: `event.biome_deep_dark_adjacent` and `event.ancient_city_found` stay separate
triggers, not one collapsed into the other.** They're genuinely different moments in real play -
Deep Dark is a real, separate biome you can wander into well before (or without ever) stumbling on
an actual Ancient City structure generated within it. Biome-entry should read as ambient,
building dread ("it's gotten quiet"); structure-found should read as a bigger, rarer discovery
moment ("we found the city itself"). Revisit only if playtesting shows the two firing close
enough together to feel redundant.

**Engineering note (not yet built):** first-time-per-biome detection needs a small persisted "seen
biomes" set per companion (or per player - undecided, see open question below), checked
periodically against `Level.getBiome(pos)` the same staggered way every other bark check already
works.

**Open question:** seen-biomes tracking per companion or per player? A player with several
companions arguably shouldn't get the same "first jungle" bark from every one of them
independently - leaning toward per-player, mirroring how relationship data is already
per-player-per-companion, but the *seen-biome set itself* might make more sense shared across a
player's whole roster rather than duplicated per companion. Decide during implementation.

### Underground depth-and-duration triggers

A paired pair of triggers riding the existing memory-log pipeline: `event.underground_extended`
(fires while underground, on a real trip) and `event.sunlight_return` (fires on return to the
surface), both keyed off two values tracked for the duration of one continuous underground stretch
- **time spent underground** and **deepest Y-level reached** during that stretch.

**Band the two values together; don't pick a line from each independently.** Two independent axes
produce incoherent combinations - a short, shallow trip could accidentally read as an "exhausted,
relief" line just because duration alone crossed some threshold, even though nothing about the
trip actually justified that tone. Banding considers both together as one reaction tier:

| Depth band | Tone | Example (surface-return line) |
|---|---|---|
| Shallow (near-surface, well-lit-adjacent) | Casual, barely worth remarking on | "Back up already? Barely felt like we left." |
| Mid-depth (standard mining range) | Normal underground-callback baseline | "Still adjusting to actual sunlight." |
| Deep (approaching the world's lowest layers) | Heavier - exhaustion, relief, unease | "Still can't believe how far down that was. Glad to see the sky." |
| Extreme depth + long duration together | Top-tier reaction, both variables pushed | "Still not sure my eyes have adjusted. That was a long way down for a long time." |

Personality still does the same voicing work it does everywhere else in this system - the band
picks *which pool*, personality picks *how that pool gets voiced* (Zealous Crusader treats
bottoming out near bedrock as a badge of honor; Bashful Bloomer treats the same band as
unsettling; Rational One just states the Y-level) - identical separation of concerns to
tier-vs-personality throughout §2.

`event.sunlight_return`'s immediate bark should fire off the same band the eventual callback later
draws from - a shallow trip should produce little to no immediate bark at all (not everything
needs a reaction), a deep one a genuine "finally" - one depth-banded value feeding both the
immediate bark and the later callback, no duplicated banding logic between the two.

**Exact band cutoffs (Y-levels, tick durations) are deliberately left provisional, not locked in
here** - this codebase has no existing depth-band precedent to anchor against (`ai/mining` has no
Y-level constants of its own; it operates on whatever a Work Site's geometry defines), so real
numbers should be grounded against vanilla's own world-height conventions (build limit, sea level,
where ore generation actually thins out) at implementation time, not guessed at design time.

**Data-model note:** `RelationshipMemoryEntry.detail` (added for the ore/mob recall work) is a
single opaque string, not a general multi-field context payload. The simplest path for this
trigger is to resolve the band into an already-appropriate display string once, at record time
(the same pattern ore/mob names already use) rather than storing the two raw numbers and
re-deriving a band later - cheaper, and consistent with existing precedent. The trade-off: if band
boundaries are retuned after a memory is already recorded, that memory keeps whatever band it was
given at the time, not the new boundaries. Acceptable given how short-lived callback-eligible
memories already are (evicted or surfaced well within the existing 20-minute "not stale" window).

**Engineering note (not yet built):** needs a small continuous-tracking mechanism - most likely a
per-companion "currently underground since tick X, deepest Y seen so far" state, updated
periodically while below some sky-visibility or Y-level threshold, cleared and evaluated the
moment the companion surfaces. New state, not a reuse of anything that exists today.

**Status:** design captured here per direct user request. **All three trigger families are now
implemented** (see IMPLEMENTATION.md's "Extended Environmental Triggers" sections) - biomes,
structures ("places"), and the underground depth/duration pair, all shipped in the same session,
each per direct user request as the previous one landed.

**Underground implementation notes, decided during implementation:** "underground" is detected via
vanilla's own `Level.canSeeSky(BlockPos)` (a real sky-light check, not a Y-level guess) rather than
a bare Y-level threshold - this correctly handles a mountain tunnel well above sea level (still
"underground," no sky access) and a shallow surface depression at a low Y (still "outdoors," sky
visible), which a Y-level-only heuristic would get wrong in both directions. Exact band cutoffs,
left provisional in this appendix, were grounded at implementation time against real vanilla
world-height facts: `SHALLOW` is Y ≥ 40, `MID` is 0 ≤ Y < 40 ("standard mining range"), `DEEP` is
Y < 0 (below the deepslate transition, "approaching the world's lowest layers" per this appendix's
own phrasing), and the `DEEP`→`EXTREME` escalation requires 12,000 ticks (10 minutes) of continuous
duration - a `DEEP` trip that stays quick never escalates, matching the appendix's own "duration
alone shouldn't escalate a shallow trip" reasoning applied symmetrically. `SHALLOW` never produces
a bark at all (for either trigger) - the appendix's own "a shallow trip should produce little to no
immediate bark at all" taken literally, rather than just toning down shallow content. The
`RelationshipMemoryEntry.detail` question this appendix flagged didn't end up applying here after
all - depth/duration is baked directly into the *trigger key itself*
(`event.sunlight_return_mid`/`_deep`/`_extreme`), the same per-type-trigger-not-parameter principle
this whole appendix is built on, rather than a detail string on a single shared trigger.

**Structure implementation notes, decided during implementation:** "Temple" maps to *either* a
desert pyramid or a jungle temple (both share the appendix's own "loot-tempting but trap-wary"
identity, and vanilla has no single structure or tag for "temple" covering both) - vanilla's
`#minecraft:village` and `#minecraft:mineshaft` structure tags already exist and cover every
biome/mesa variant of each, so those two triggers needed no similar either-or handling. Detection
is per-companion, matching the biome triggers' own resolution of the same open question. "Found"
means the companion is standing on an actual generated *piece* of the structure (`StructureManager
.getStructureWithPieceAt`), not merely inside the structure's overall bounding box - meaningful for
something like a village, whose bounding rectangle can span a lot of empty terrain between houses.

**Biome implementation deviated from the appendix's open question in one place, decided during
implementation rather than left open:** seen-biomes tracking ended up per-companion, not
per-player - matching the entity-owned-state pattern every other piece of this system already
uses (relationships, personality, gift affinities, defeat count all live on `CompanionEntity`,
none on the player), rather than inventing a new player-attached-data mechanism this codebase has
no precedent for. The "multiple companions might each independently bark about the same first-time
biome" quirk this raised as a concern already exists identically for every other bark trigger
(two companions following one player into a fresh area can already both bark `event.day` at dawn
independently) - nothing in this system suppresses cross-companion redundancy anywhere today, so
biomes firing the same way is consistency, not a new gap.
