# Dropzone Companion - Passive Bond (time together) (draft v1)

Status: BUILT 2026-12-19 (see section 6 for where the code settled a detail); not seen in a live game. Target: Minecraft 1.21.1 and NeoForge 21.1.248. This is the small slice that growth decision D5 (`docs/growth-system-spec.md`) asks for before Growth M5. It stands alone: it changes the existing bond, not the growth system, and it is useful without growth.

---

## 1. Why and what

Only gifts raise the bond today. `adjustRelationshipPoints` has one gameplay caller, `receiveGift`, with these deltas: hated -20, disliked -8, neutral +3, liked +10, loved +20, golden food +35. Gifts have no cooldown. Bonded needs 700 points, so reaching the Heart track's top tiers means a gift stockpile. This slice adds a slow, capped gain for time spent with the companion, so the bond can also grow by play.

Decided by the maintainer on 2026-12-19:

| Question | Answer |
| --- | --- |
| Pace | 1 point per minute together, capped at 12 per 20-minute window. |
| What counts | Only while the companion is following the owner. Staying, wandering, and working at base earn nothing. |
| Scaling | Flat from Stranger to Bonded. |

---

## 2. Rules

Evaluated on the server, once per 40 ticks per companion, by a second `CompanionPeriodicSocialGoal` registered beside the noticing one. The goal has no flags and always runs, the same shape as the existing presence check.

A pass counts as time together when all of these hold:

- the companion is tame, awake (not sleeping), and its mode is `FOLLOW`;
- its owner is an online player in the same level, alive, and not a spectator;
- the owner is within 24 blocks (a sanity guard for a straggler off its path, such as one stuck behind a wall or being rescued from a pit).

Accrual:

- A pass adds the game ticks since the previous pass, capped at 80 (two intervals), so an unloaded chunk, a server pause, or a long gap earns nothing extra. A pass that does not count as together adds nothing.
- Every 1200 accrued ticks (one minute) is one point, and the remainder carries to the next pass.
- The cap window is `gameTime / 24000`, the same length as a Minecraft day but measured on game time, so sleeping does not shorten it and `doDaylightCycle` being off does not freeze it. When the window index changes, the points gained in the window reset to 0. At 12 points gained, further accrual in that window is discarded.
- Each point goes through `adjustRelationshipPoints(ownerId, 1)`. Tier crossings therefore already raise `RelationshipTierChangeEvent`, the tier bark, and the client tier sync, and the growth spec's recompile hook (section 6.2) is written to listen to that same event. No new event, line, or message. No memory-log entry is written.

Every companion earns separately, so a party of three earns three times what one does. Accepted.

Pace with time alone (no gifts), at the cap, 3 windows per hour of play:

| Tier | Points | Windows | Play time |
| --- | --- | --- | --- |
| Acquaintance | 50 | 4.2 | 1.4 hours |
| Friend | 150 | 12.5 | 4.2 hours |
| Close | 350 | 29.2 | 9.7 hours |
| Bonded | 700 | 58.3 | 19.4 hours |

A loved gift (+20) is worth about 1.7 windows; a golden food (+35) about 3.

---

## 3. State and code

- New pure class `social/PassiveBond`: three values (window index, points gained in the window, accrued ticks), one method that takes the current game time and whether the pass is together and returns the points to award, and save and load. It names no Minecraft type, so it is unit-testable.
- `CompanionEntity`: one `PassiveBond` field, one `PassiveBond` NBT tag in the two save methods (a missing tag loads as zeros, so old saves are unaffected), one goal line beside the noticing one, a reset call in `release()` beside `noticing.reset()`, and a small private method that checks the conditions above and applies the points.
- The state belongs to the current owner, not to a player id. `release()` clears it, because a new owner starts a new relationship.
- `docs/IMPLEMENTATION.md` gains a short subsystem entry. The constants (1200, 12, 24000, 80, 24) live in `PassiveBond` and are not configurable in this slice. A server config can come later if the rates need to be tuned by operators.

Removal is five edits: delete `PassiveBond`, the field, the NBT tag lines, the goal line, and the `release()` call, plus the implementation entry. Points already earned stay, because they are ordinary relationship points.

---

## 4. Tests

JUnit on `PassiveBond`:

- one point per 1200 accrued ticks, with the remainder carried;
- the cap at 12 within a window and the reset when the window index changes;
- a long gap between passes counts as 80 ticks;
- a pass that is not together adds nothing;
- save and load round-trip, and a missing tag loading as zeros.

GameTests, using the existing mock-owner helpers and a pass method that takes the game time:

- a following companion near its owner earns a point after enough passes;
- Stay, a sleeping companion, an owner more than 24 blocks away, an owner in another dimension, and a spectator owner each earn nothing;
- a tier boundary crossed passively raises `RelationshipTierChangeEvent` exactly once;
- release clears the state.

Manual check in `runClient`: follow for a few minutes and read the points with `/dropzone debugrelationship`, which prints the total after applying its delta (use a delta that its argument accepts, such as 1, and subtract it).

---

## 5. Risks and open points

- **AFK.** Standing still while following still counts. The cap bounds it to 36 points per hour, so Bonded by idling costs about 19 real hours. Accepted.
- **Gifts stay faster.** With no gift cooldown, a stack of liked items still outpaces time. Changing gifts is out of scope here.
- **Fixed numbers.** All five constants are guesses until played. They sit in one class.
- **Benched.** A bonus for fighting together, slower gain at higher tiers, and a stop at Close were offered and not chosen. The first would add a combat listener to a slice meant to stay tiny.

---

## 6. As built

- The previous pass's game time is a fourth value, kept in memory only. The accrual rule needs it, and not saving it means a long gap across a save can never pay out: the first pass after a load only starts the clock.
- The saved form is one long array under the `PassiveBond` tag (window index, points in the window, accrued ticks), written only when not all zero; saved values are clamped on load.
- Reaching the cap drops the accrued remainder, so a new window starts from zero progress.
- The goal calls `CompanionEntity.tickPassiveBond`; `applyPassiveBond(long gameTime)` is public so GameTests can drive passes at chosen times without waiting.
- A dead owner also counts as not together, beside the spectator rule. The conditions are gathered into `PassiveBond.Circumstances` so the whole rule is unit-tested, because the GameTest mock player cannot be made a spectator.
- Details and tests: the Passive bond section of `docs/IMPLEMENTATION.md`.
