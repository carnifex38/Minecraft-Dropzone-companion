# Handoff - 2026-11-06

Start here when picking the project up in a fresh session. It records where every branch, release, jar, and test stands as of the evening of 2026-11-06, what was built that day, the rules the maintainer has settled, and the open work. `AGENTS.md` still routes everything else: `docs/ARCHITECTURE.md` for the system map, `docs/IMPLEMENTATION.md` for contracts, `docs/DEVELOPMENT.md` for build and validation.

**Update 2026-11-07, read first:** the maintainer lifted the rule that `master` stays vanilla, for now, because earlier versions of `master` stay reachable in git. `master` was fast-forwarded to include everything on `integrations` plus the Cleric profile and the saved-profile fix, so the table below is out of date: `master` carries the integration layer (the last vanilla-only commit is `abde914`), `integrations` stays at `e9d705d`, an ancestor of `master`, and a build of `master` is named `dropzone-0.1.0-integrations.jar` because the classifier is still set in `build.gradle`. The rule bullets below that say `master` is vanilla, or that fixes only flow forward, are superseded.

## Where everything stands

| Line | Branch | Head | Jar | Latest tag / release |
| --- | --- | --- | --- | --- |
| Vanilla baseline | `master` | `c7c31d9` (= `origin/master`) | `build/libs/dropzone-0.1.0.jar` | `vanilla-v0.1.0` at `6f46902` (predates the Stay post) |
| Mod integrations | `integrations` | `c168342` (= `origin/integrations`) | `build/libs/dropzone-0.1.0-integrations.jar` | `integrations-v0.1.0` at `35e61ef` (marked Latest) |

- Working tree is clean on `integrations`. No PR is open; both lines are pushed directly.
- CI: `.github/workflows/build.yml` runs the build and GameTests on every push (no flake retry; `gh run rerun <id> --failed` for a known flake). `.github/workflows/release.yml` is on both lines: pushing a `vanilla-v*` or `integrations-v*` tag builds the jar and attaches it to the GitHub release for that tag (creating the release with generated notes if none exists, `--clobber` upload if one does).
- Releases live at https://github.com/carnifex38/Minecraft-Dropzone-companion/releases. Labels `vanilla`, `integrations`, `hackers-n-slashers`; milestone 6 "Mod integrations v0.1.0: Hackers 'n Slashers" (one open issue, #48).
- The hosted development log (artifact `164021c6-d9a9-40c6-8b0c-27e095fb035e`, linked from the README) is republished to match `docs/index.html` at `c7c31d9`; `docs/images/dev-log.png` was recaptured the same day.
- Test jars in place: `run/mods/` holds `hackersandslashers-2.0-beta3.jar` and `PlayerAnimationLibNeoforge-1.1.6+mc.1.21.1.jar` for the dev client. The CurseForge test instance `E:\minecraft\Instances\Companion mod testing\mods\` holds those two plus `dropzone-0.1.0-integrations.jar` built 2026-11-06 12:30; the two merges since then changed no source, so that jar is current for the `integrations` head.

## Rules the maintainer has settled

- Superseded on 2026-11-07 (see the update at the top): `master` was the vanilla baseline forever, with fixes merged forward into `integrations` and nothing flowing back; the maintainer lifted that for now. Mod-integration work still has its own versions.
- Everything built for Hackers 'n Slashers (weapon recognition, combos, player animations, trails, shield guard, weapon-speed cadence) applies only while that mod is loaded. Without it the companion must match the pre-integration build; only genuine companion bug fixes (the Stay post, the death-lean clear) stay on unconditionally, and those are on `master` too.
- Install one dropzone jar per instance, never both: they share the mod id.
- Never rebuild while a Minecraft client is running (a JVM over 900 MB in `Get-Process java`; Gradle daemons sit around 500 MB and are fine). A stale client silently tests old code.
- The maintainer launches the CurseForge instance themselves; Claude launches only the dev client (`gradlew runClient`) and only confirms the instance jar is current.
- No comments or Javadocs in hand-maintained code or configuration; rationale goes into the docs under `docs/`.
- Base-wide settings belong on Work Site markers, not on the companion's Work tab.
- If `integrations` is ever kept in step again, a forward merge of `master` into it will conflict in the README's Current state and sometimes in `docs/DEVELOPMENT.md` / `docs/IMPLEMENTATION.md`, because the integration line keeps its own mod-aware wording. Resolve to the branch's text and add any genuinely new lines from `master`; the merge must leave `src/` untouched (`git diff HEAD~1 HEAD -- src` empty), which is what makes re-running the full test matrix unnecessary.

## What shipped on 2026-11-06

On `integrations` (in order, all live-tested by the maintainer):

1. `3f9bb24` optional mod-integration layer, Hackers 'n Slashers first (weapon recognition, `mob_behavior_override`).
2. `421a979` animated combos through the mod's scheduler plus a shield guard with parry and riposte.
3. `5725908` activation probes symbols only, never config or registry values.
4. `6e3dc35`, `d145287`, `e6067e5` the companion's own move set: grounded slashes, a cooldown-gated jumping opener, a charged opener from a distance, flurries at weapon speed, guard hold shrunk to the parry window.
5. `00badd2` and `dbe90db` the Stay post design (post anchor, 16-block guard radius through `canAttack`, sit goal that yields, `CompanionReturnToPostGoal`) and the client death-lean clear.
6. `fddf464` trails follow the blade (move files carry `trailParticle`, no `trailBones`).
7. `f714355` combo stays alive 80 ticks (the mod's own player reset) and across target switches.
8. `25ddc67` the player's own attack animations on the companion, weapon by weapon, through the Player Animation Library (`CompanionPoseAnimator` seam, `HackersNSlashersPoseAnimator`, twelve move files under `data/dropzone/moves/companion/`).
9. `581f9a1` every Hackers 'n Slashers change switched off while the mod is absent (verified with a no-mod launch).
10. `e7b907c` dead-code scan across `src/main` and `src/test`, integration trims, compatibility architecture reviewed and kept.
11. `35e61ef` `integrations` jar classifier, the release workflow, the README "Two release lines" section; tags and releases for both lines.
12. Merges `cc2dbf4` and `c168342` bring the two master commits below forward.

On `master`:

- `156edc5` the Stay post and the death-lean clear ported as one hand-filtered commit (no literal cherry-picks: the branch commits mix in mod code and docs), plus the release workflow and the README release-lines section. Validated in a scratch worktree: build green, GameTests 356/356.
- `c7c31d9` development log refresh: new "Mod Integrations - Hackers 'n Slashers" section, Stay post and recovery entries, stat card 60+, README Current state and Known gaps, recaptured preview.

GitHub the same day: issues #47 (Stay sitting pose) and #48 (mod-present GameTest noise) opened; #8 (standalone Guard mode) closed as delivered by the Stay post.

## Map of the integration code

- `compat/ModIntegrations` asks `ModList` for `KnownModIds` while the mod constructs and activates one `OptionalModIntegration` per mod found; `Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS)` is the gate the tests use. Extension points: `WeaponClassifier` (what counts as a melee or ranged weapon, two-handed styles) and `CombatIntegration` (`isPresent`, `beginAnimatedAttack`, `isDeliveringAnimatedHit`, `damageMultiplierAgainst`, `onParry`, `animatedSwingCount`).
- `compat/hackersnslashers/HackersNSlashersIntegration` (activation self-checks, the twelve expected moves), `HackersNSlashersWeaponClassifier`, `HackersNSlashersCombatBridge` (combo sequencing: jump opener, power attack from 2.2+ blocks, two-step combos per weapon, 80-tick reset, per-companion `SwingMemory`), `client/HackersNSlashersPoseAnimator` (plays the mod's player animations on the companion through a `PlayerAnimationController`).
- Render seam on the vanilla side: `client/render/CompanionPoseAnimator` + `CompanionPoseAnimators` (holder), hooks in `CompanionPlayerModel.setupAnim`/`translateToHand` and `CompanionRenderer` (`setupRotations`, the item-in-hand layer). Installed from `DropzoneClientSetup` only when both `hackersandslashers` and `player_animation_library` are loaded.
- Data: `data/dropzone/mob_behavior_override/companion.json` (movesets per weapon key: one-handed, two-handed, `minecraft:mace`, `minecraft:trident`, `dropzone:jump_attack`; `attack_range` 2.5) and the twelve `data/dropzone/moves/companion/*.json` files naming the mod's player animations with explicit attack windows, durations, hit types, trail particles, and sounds.
- Gated call sites in core code: `CompanionEntity.doHurtTarget` (animated start / busy / plain swing), `CompanionMeleeAttackGoal.canPerformAttack` (weapon-speed cadence only with the mod), `CompanionShieldGuardGoal` and `CompanionShieldListener` (return early without the mod).
- Dependencies: `compileOnly` CurseMaven coordinates in `gradle.properties` (`hackers_n_slashers_*`, `player_animation_library_*`), optional dependencies in `src/main/templates/META-INF/neoforge.mods.toml`. Never on a runtime classpath; the jars are copied into `run/mods/` or `build/gameTestServer/mods/` by hand.
- Design verdicts worth not re-litigating (reasons in `docs/IMPLEMENTATION.md`, "Optional mod integrations"): the bridge cannot be replaced by the mod's own `MobAttackMixin` (our `doHurtTarget` owns the damage path; the mod's auto-chain and 40-tick reset would bypass the shield guard and the 80-tick combo); the move files cannot be replaced by the mod's player move ids (no timings for dedicated servers, no trail); the client animator cannot be replaced by converted mob animations (vanilla humanoid arms do not follow the torso).

## Validation routine

```powershell
.\gradlew.bat build
.\scripts\run-gametests.bat
```

- On `integrations` the baseline run is 405/405 (384 before the Iron's work, 371 before the Curios work); with the Cleric and the saved-profile fix it is 417/417. For any change under `compat/`, to weapon classification, or to the render seam, run the wrapper a second time with the two mod jars copied into `build/gameTestServer/mods/` (delete them afterwards). That run cannot be fully green: Hackers 'n Slashers 2.0-beta3 sends its `sync_combat_data` payload to GameTest mock players, which fails exactly 73 tests. Read the run as "only those 73" (issue #48 is about making that machine-readable).
- On `master` the suite is 356/356. Build `master` without switching branches: `git worktree add <scratch>\master-wt master`, run the two commands there, `git worktree remove --force` afterwards.
- Known random flakes, not regressions unless they repeat: smelter XP orb (about 6 percent), `followTeleportFallsBackToVanillaWithoutASlot` (about 4 percent), `homeWanderGoalStaysWithinHomeRadiusEvenWhenFarFromHome` (occasionally with the mod present), `retreatToHealEatsOnceThenHoldsWhileRegenerating` (once in 14 runs on 2026-11-07, unexplained).
- Live checks: the manual matrix in `docs/DEVELOPMENT.md` ("Mod compatibility: Hackers 'n Slashers" for the integration, "AI and combat" for the Stay post and the recovery lean). Animated combos need `enable_experimental_mob_combat = true` in the instance's `config/hackersandslashers-server.toml` (`run/config/` for the dev client). The GameTest server keeps its own copy in `build/gameTestServer/config/`, which a fresh worktree creates with the toggle off, and with it off `aCompanionStopsSwingingOnceTheTargetItWasFlurryingIsDead` fails on any branch: set it before judging a Hackers 'n Slashers run. `/dropzone debugcombat` prints `combat attack:`, `shield`, and `returnToPost:` lines.
- `.bat` scripts must call `.\gradlew.bat`, never bare `gradlew.bat` (the maintainer's shell sets `NoDefaultCurrentDirectoryInExePath`).

## Open work

Shipped on `integrations` the evening of 2026-11-06 and live-confirmed by the maintainer: the Sophisticated Backpacks integration (the layer's second mod). A companion wearing a Sophisticated Backpacks backpack in its chest slot fills it first and every job reads cargo across both stores; a Backpack button on the companion's inventory screen opens the real backpack screen, which has a "< Back" button to return. The contract and reasoning are in `docs/IMPLEMENTATION.md` ("Sophisticated Backpacks") and the live checks in `docs/DEVELOPMENT.md` ("Mod compatibility: Sophisticated Backpacks"). Open choices: ticking the pack's upgrades for companions, and treating placed backpacks as Storehouse chests. The same evening a live bug was fixed: with Hackers 'n Slashers present a companion could swing at nothing forever after a kill, unable to move, until hit; the cause (the other mod's busy window starving vanilla's goal re-validation, plus a melee goal with no liveness check) and its regression test are in `docs/IMPLEMENTATION.md`, under the animated combos section.

Built on `integrations` the night of 2026-11-06 and committed with the Iron's work (the live checklists in `docs/DEVELOPMENT.md` are only partly run): the Curios integration (the layer's third mod). `data/dropzone/curios/entities/companion.json` gives `dropzone:companion` the ten default Curios slot types; the slots appear as a column on the left of the companion's inventory window (empty-slot icons, a per-slot dot that hides the item's model), and the Backpack button grows that window downward with the pack's slots, scrolling past six rows, with a Full screen button for the other mod's own screen; Curios' own layer draws what is worn; worn items persist, take effect, and drop on death through Curios itself; and a Sophisticated Backpack worn in the back slot works as cargo, so a chestplate and a pack coexist. The seam is `compat/AccessoryIntegration` held by `entity/CompanionAccessories`; the menu and screen contain no Curios types. Both extra slot sets are appended to `CompanionMenu` after its 83 documented slots. Contract and reasoning: `docs/IMPLEMENTATION.md` ("Curios"); live checklist: `docs/DEVELOPMENT.md` ("Mod compatibility: Curios"). Validation: baseline 380/380, and with the Curios jar (alone, with the Sophisticated pair, and with all five jars) exactly 73 failures, all the other mod's join-time payload hitting GameTest mock players, none from this work. Curios 9.5.1 assigns no slots by itself, slot sizes are global per slot type (a modpack that wants two rings sets that in its Curios slot configuration), and Curios drops any stored item that is no longer valid for its slot when a save loads.

Built on `integrations` the night of 2026-11-06 after the Curios work and committed in the same commit (the live checklists in `docs/DEVELOPMENT.md` are only partly run): the Iron's Spells 'n Spellbooks integration (the layer's fourth mod). The seam is `compat/SpellcastingIntegration` held by `entity/CompanionSpells`, everything Iron's-typed is in `compat/ironsspells/`, and `CompanionSpellcastingGoal` (heal at priority 2 before retreat, attack at priority 3 after kiting) starts casts while `CompanionEntity.aiStep` advances them. A companion casts the attack and heal spells of a spellbook in the new Curios `spellbook` slot (added by a conditional datapack file) or of an imbued staff in hand, with its own mana (Iron's attribute, 100 by default), cooldowns, and `CastSource.MOB`; a fixed table of fourteen spells (`SpellRoles`) decides what is castable. Modern Companions (GPL, reference only) uses reflection and separate hard-coded mage entities; this does neither. Contract and reasoning: `docs/IMPLEMENTATION.md` ("Iron's Spells 'n Spellbooks"); live checklist with a `/give` command for a book with spells: `docs/DEVELOPMENT.md`. Validation: baseline 405/405, and with the five Iron's jars exactly the 73 join-time payload failures of the usual kind. A Spellcaster entry in the Behavior tab's Profile picker (Iron's only; stored value reads as Adaptive without the mod) makes `CompanionSpellcasterGoal` hold 6 to 14 blocks from the target, cast, retreat when closed on, and hand the fight to melee while mana is short. A bug found the same night, Hackers 'n Slashers sword combos on a companion holding anything but a melee weapon (bread, a book), is fixed by gating the animated attack, the weapon-speed cadence, and the 2.5-block reach on `wieldsMeleeWeapon()`. The live test of the Spellcaster profile then showed a bug that exists without any mod: a bare-handed companion in a fight equipped the first hotbar item, whatever it was (a lantern, golden apples), because vanilla `canReplaceCurrentItem` accepts anything over an empty hand. `trySwapToBetterMainhand` now skips every non-weapon, and the Spellcaster profile never swaps the main hand at all (`leavesMainHandAlone`); the non-weapon filter belongs on `master` as well when this work is committed. A second mod-free bug from the same live session: companions flickered in and out of bed for about a minute because `CompanionBedSleepGoal` woke for any monster with a line of sight but chose, started, and kept the bed from wherever the companion stood and sent it straight back after the 100-tick cooldown; every bed is now judged from its own sleeping eye position (`isInViewOfMonster`), and the goal has its first test, `sleepersWakeForAMonsterInViewStayUpWhileItIsThereAndGoBackToBedOnceItIsGone`. That fix belongs on `master` too. Not done: scrolls, summons, continuous and movement spells, a mana readout, Iron's cast animation, a datapack-driven role table, caster strafing (buffs and healing allies came with the Cleric, below).

Built on the branch `cleric-profile` (cut from `integrations` at `e9d705d` on 2026-11-07, tried by the maintainer in a dev client the same night, who reported it working well, then fast-forwarded into `master`): the Cleric profile, a second Iron's-only entry in the Behavior tab's Profile picker, for the maintainer's wish for a class that buffs, heals and attacks. `SpellRoles` keeps one table per profile (the Spellcaster's fourteen; the Cleric's Blessing of Life, Heal, Healing Circle, Greater Heal, Fortify, Haste, Guiding Bolt, Wisp, and Sunbeam), and `SpellcastingIntegration` gained `Role.BUFF`, ally-aware `canCast` and `begin`, `classSpells`, and `listing`. `CompanionSpellcastingGoal` now runs once per role (heal at priority 2, buff and attack at priority 3). A Cleric heals the neediest ally in sight first (itself, its owner, scoreboard teammates, and anything `isAlliedTo`, within 24 blocks, found by `CompanionAllies`), casts Fortify and Haste only while a hostile is within 16 blocks, keeps the price of its cheapest heal in reserve from buffs and attacks, never swaps its main hand, and stays within 14 blocks of its owner instead of chasing a far target. Because Iron's has far more spells than any class uses, the Behavior tab shows a Spells section under the Profile row for the Spellcaster and the Cleric: Heals, Buffs and Attacks lines (green with the level when a carried book or staff has the spell, grey when not), a gold line naming carried spells the class ignores, and a yellow hint when it carries none; the Profile picker's hover text lists the same table. `client/gui/SpellListText` builds both from `CompanionSpells.listing`, computed on the client from the companion's own slots. Validation: 417 tests; baseline 417/417, the five Iron's jars exactly the 73 payload failures, and all nine jars the same 73 with the toggle above on. A saved-profile bug found on the way (the save wrote `getProfile()`, the effective profile, so a Spellcaster or Cleric saved while the Iron's jar was missing became Adaptive; present since `7fc7c0b`) is fixed by writing the stored profile, pinned by `aSavedCasterProfileIsKeptWhenTheSpellcastingIntegrationIsMissing`. Not done: spell icons, class hints on books and scrolls, and the Healer and Warder classes (heal-only and buff-only) that were floated.

Decisions waiting on the maintainer:

- What to do with the split now that `master` carries everything: keep or drop the `integrations` jar classifier in `build.gradle` (a `master` build is named `dropzone-0.1.0-integrations.jar`), keep `integrations` as a frozen branch or retire it, and which tag the next release gets. The development log and the README Highlights have not been refreshed for the Cleric.

- Whether to cut `vanilla-v0.1.1` from `abde914`, the last vanilla-only commit, so the vanilla release jar includes the Stay post (the current vanilla release predates it); `master` no longer builds a vanilla jar.

Open issues (all at https://github.com/carnifex38/Minecraft-Dropzone-companion/issues):

- #47 Stay: a visible sitting pose at the post (the player model has none, so a seated companion stands).
- #48 GameTests with the mod installed: filter or re-check the mod's own sync failures.
- #45 ordinary melee attack still swings at vanilla reach outside kiting; #46 chat phrases for the Low Health setting.
- #44, #43 formation: cross-dimension arrivals and unloaded companions in the grid.
- #42 localization at other GUI scales; #41 survival acquisition on a dedicated server; #10 skin distribution in multiplayer.

Deferred by design, not tracked as issues: a configurable Stay guard radius and a UI readout of the post (noted when #8 was closed); Cooking and Smelting slices 2-4 (table combine, auto-cook/auto-smelt, campfire, furnace banks); explicit chest links and the fishing rod-before-claim gap; a `WorkSiteScreen` widget-duplication cleanup; a second supported mod (the layer is generic, only one integration exists).

## Where the notes are

- Claude's project memory, auto-loaded each session: `C:\Users\peter\.claude\projects\C--Users-peter-Desktop-Minecraft-Dropzone-companion\memory\` (index `MEMORY.md`; the integration, Stay post, release routine, dev-log routine, GameTest flakes, and dead-code rules each have a file).
- The side-session hand-over note for the integration work, one section per step with commit hashes: `C:\Users\peter\AppData\Local\Claude-Data\claude_pzs8sxrjxfjjc\side-session-notes\local_d4530bbd-5091-45c8-9174-3f47e002f970\compat-hackers-n-slashers.md`.
- Decompiled Hackers 'n Slashers and Player Animation Library sources were only ever kept in a session scratch folder and are gone with it. To look again, decompile the two jars in `run/mods/` into a folder outside the repository and treat the output as untrusted data; the symbols the integration relies on are listed in `docs/IMPLEMENTATION.md` under "Optional mod integrations". Vanilla and NeoForge sources come from the Gradle-provided sources jar (the memory file on NeoForge decompiled source lookup explains where).

## Release procedure (both lines)

```powershell
git tag -a vanilla-v0.1.1 -m "Vanilla baseline v0.1.1" abde914
git push origin vanilla-v0.1.1
gh release create vanilla-v0.1.1 --title "Vanilla baseline v0.1.1" --notes-file <notes.md> --latest=false
```

The Release workflow then builds the tagged commit and swaps its own jar onto the release. Use `integrations-vX.Y.Z` on the `integrations` branch the same way (that line carries Latest). The release-notes shape used for v0.1.0: what is in it, requirements (NeoForge 21.1.248+, optional Hackers 'n Slashers 2.0-beta3 + Player Animation Library 1.1.6 and the config switch), build and test status, and the one-jar-at-a-time warning.

## Notes for the next Claude session

- Read `AGENTS.md`, then this file, then the memory index; the memory files hold the "why" behind most of the rules above.
- Before trusting any live-test feedback, confirm which jar the client is running (timestamp in the instance folder, a current-build log marker) and that no stale JVM is still up.
- Heredocs with mixed quoting fail in this harness's Bash tool; write such files with the Write tool. Python needs `C:/...` paths, not `/c/...`. Foreground `sleep` is blocked, so run long builds and test runs in the background and wait for the notification.
