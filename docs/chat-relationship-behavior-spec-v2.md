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

0. **Scaffolding** — persisted relationship data container (points, tier, memory log). Prove
   save/load round-trips. No behavior yet.
1. **Personality Data Schema** — JSON loader/registry; one personality; right-click prints a line
   to chat. Don't proceed until this works end to end.
2. **Relationship Core** — point gain/loss, tier thresholds, tier-change event hook.
3. **Canned Interactions** — right-click talk/pet pulling tier-appropriate lines. Validate tier
   changes delivery, not just unlocks.
4. **Gifting** — tag resolution, point deltas, reaction dialogue, neutral fallback.
5. **Event Barks** — 3–4 game events, cooldown-gated, personality-weighted. Death respawn bark +
   count increment belong here.
6. **Memory Callbacks** — timestamped log + periodic weighted surfacing. Death callback + death
   threshold comments belong here too.
7. **Chat Input:**
   - **7a** keyword/intent matcher with fallback pool, including named addressing to resolve which
     companion is being spoken to before matching what was said.
   - **7b** route social intents into the existing dialogue system.
   - **7c** input normalization/minimal typo-tolerance.
   - **7d** world-state query layer (observation log + POI lookup, dialogue-wrapped).
   - **7e** action/command intents routed to the existing AI goal system, paired acknowledgment
     bark, invalid-state fallback.
8. **Conversation State** — short-lived "awaiting reply" tracking.
9. **Companion-to-Companion Banter** — proximity/chat trigger + compatibility matrix.
10. **Speech Bubble UI** — world-space billboard renderer, text wrap/timing/queueing, base pixel
    style, swappable style config. Deliberately after chat/barks are working, since the bubble
    just needs a text source to render — build it against real output, not stubs.
11. **Player Config Screen** — central config-gate check wired into every existing trigger point
    (barks, callbacks, banter, chat responses, command acks, bubble), master on/off, per-category
    toggles, frequency sliders, client/server value split per §8. Deliberately last among the
    "systems" milestones, same reasoning as the bubble — gate real triggers, not stubs, and every
    trigger point this needs to hook already exists by now.
12. **Scale to Full Roster** — remaining personality JSON files. Content work, not engineering.

**Sequencing principle:** one personality fully vertical through the whole pipeline before
adding more; the speech bubble and config screen go in once there's real dialogue/trigger traffic
for them to attach to; milestone 12 is pure writing once the pipeline is proven.
