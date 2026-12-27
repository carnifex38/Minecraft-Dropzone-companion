# Performance audit tracker

Record of the 2026-09-16 tick-budget audit of `master` at `da28b95`. Each entry is a routine that can strain the server thread (or, in the client section, the render thread): where it lives, how often it runs, its worst case, the proposed fix, how to measure it, and its status. Nothing here was measured live; every claim was verified by reading the cited code and the decompiled 1.21.1 sources (see "Vanilla facts relied on"). Line numbers are as of `da28b95` - re-find by the method name when they drift.

Update the Status of an entry whenever it is fixed, dismissed, or re-measured, and record the commit or the measurement. Status values: `Open`, `In progress`, `Fixed (<commit>)`, `Won't fix (<reason>)`, `Measured (<result>)`.

## Scheduler facts the cadences depend on

- Vanilla `Mob.serverAiStep` evaluates every non-running goal's `canUse()`, every running goal's `canContinueToUse()`, and every running goal's `tick()` every other game tick (ticks where `(tickCount + id) % 2 == 0`). Only goals overriding `requiresUpdateEveryTick()` tick every tick.
- `CompanionJobGoal` does not override it, so `canContinueToUse()` (line 101) calls the active behaviour's `isActive()` every other tick; only `canUse()` is behind the 40-tick `evaluationThrottle` (`getId() % 40` phase offset).
- `ai/work/TickThrottle` with a `getId() % interval` phase offset is the project's throttle convention; a new throttle without an offset re-aligns every companion onto the same tick.
- `PathSearchBudget` is the only shared per-tick budget: 3 ms of search per tick, after which searches degrade to 256 nodes. Block scans and storage censuses have per-call deadlines or none, and nothing shares them.

## Measuring before fixing

`/dropzone debugprofile` wraps every goal of every companion in place, so the job-system entries already show up under `goal:CompanionJobGoal.canUse` / `.canContinueToUse`, the home-defense scan under `goal:CompanionDefendHomeGoal.canUse`, and the probes under `pathfind:probe:<caller>`. The block scans, `StorageNetwork.sources()`/`counts()`, and the chat locator have no bucket; add an `AiProfiler` bucket around each before trusting a capture to say they are cheap.

## Index

| ID | Severity | Area | Routine | Status |
| --- | --- | --- | --- | --- |
| F1 | High | chat/social | Chat "nearest X" runs `/locate` and `/locate biome` synchronously | Fixed (9deac3c) |
| F2 | High | homebase | `CompanionRegistry.wake` blocks on `getChunk`; fan-out on dimension change | Fixed (16025c1) |
| F3 | Medium-High | jobs | Unguarded `getBlockEntity(activeSitePos)` in five site resolvers | Fixed (92544c2) |
| F4 | Low | social | Structure discovery can load structure-start chunks | Open |
| J1 | High | mining | Blocked mining site rescans geometry plus scout scan every other tick | Fixed (d1d6c13) |
| J2 | High (spiky) | husbandry | Reachability probe per animal, uncapped | Fixed (91d207d) |
| J3 | Medium | scheduler | One evaluation runs every enabled job's `isActive` in one tick; `classifyLoss` re-runs it | In progress |
| J4 | Medium | crafting/furnace/courier | Full storage census per idle evaluation; courier O(site x storehouse) | Open |
| J5 | Medium | woodcutting/fishing | Tool and rod checks rebuild the storage network with no cooldown | Open |
| J6 | Medium-Low | scheduler | Break-time deposit check bypasses the evaluation throttle | Open |
| J7 | Low-Medium | entity | Work settings and item-set strings re-parsed on every read | Open |
| J8 | Low | mining | One INFO line per mined block; per-pass prefix strings; stuck-recovery BFS allocation | Open |
| G1 | Medium | combat | Emergency retreat re-plans every goal tick; heal-phase re-flee uncapped | Fixed (b4c862b) |
| G2 | Medium | combat | Defend Home scans at the 64-block maximum and raycasts before the home filter | Open |
| G3 | Medium-Low | homebase | Bed sleep scans a home-radius cube every 20 ticks; unreachable bed never cleared | Open |
| G4 | Medium-Low | follow | Repath on every completed slot path while the owner walks | Open |
| G5 | Low-Medium | combat | Every hostile mob in the world gets a companion scan goal | Open |
| G6 | Low | combat | Kiting evaluates 15 path types every tick | Fixed (2b8e16c) |
| G7 | Low | formation | Formation refresh every 5 ticks even when the owner is stationary | Open |
| G8 | Low | combat | Threat scans are never shared between goals | Fixed (2b8e16c) |
| G9 | Low | fishing | Fake player re-resolved per tick, hook packet per tick, unthrottled repath | Open |
| G10 | Low | combat/integration | Hackers 'n Slashers weapon classification is uncached for any weapon that is not a sword or digger | Open |
| G11 | Low | combat/integration | The Cleric rebuilds its spell candidate list on every readiness, cast check, and cast start | Open |
| C1 | Medium (client) | client/skin | Remote skin download unbounded, retried forever | Open |
| C2 | Low-Medium (client) | client/gui | Local skins re-decoded on the render thread each time Customize opens | Open |
| C3 | Low (client) | client/gui | Skin picker renders a full entity per visible cell per frame | Open |
| C4 | Low-Medium | network | Never-collect and fuel payloads uncapped; full marker resync per request | Open |
| C5 | Low (client) | client/debug | Work-site preview mesh rebuilt per frame | Open |
| C6 | Low (client) | client/speech | Speech bubble text re-split per frame | Open |
| C7 | Low | network | Companion List request scans the registry twice, every 20 ticks per open screen | Open |
| C8 | Low | misc | Per-tick allocation hygiene | Open |
| C9 | Low | inventory | An open companion menu re-resolves the pack and the Curios handler for every slot every tick | Open |

## F - Freezes: synchronous work on the server thread

### F1 - Chat "nearest X" runs the `/locate` algorithms synchronously

- Where: `social/WorldQueryLocator.java` `locateStructure` (30) and `locateBiome` (39), radii at 19-20; entered from `chat/ChatQueryHandler.java` `handleLocate` (29) inside the `ServerChatEvent` handler in `chat/ChatInputListener.java`. Trigger words: `chat/ChatQuery.java` `wantsNearestLookup` (63) with `chat/FuzzyMatch.java` `toleranceFor` (14).
- Runs: per chat line that names a companion or has a sticky addressee and matches a query plus a locate keyword. Only gate: `CompanionEntity.tryConsumeWorldQueryCooldown` (1002), 600 ticks per companion, so several companions can each be asked in turn.
- Worst case: `findNearestMapStructure` at 50 chunks walks up to 10,201 placement cells; MINESHAFT has spacing 1, so that is 10,201 chunks, each generated-but-unloaded one costing a synchronous region-file read (`StructureCheck.checkStart` -> `tryLoadFromStorage`); STRONGHOLD forces the concentric-ring computation on first use. `findClosestBiome3d` at 3200 blocks / 32 step / 64 vertical step samples up to 201 x 201 columns x ~6-7 heights (~280k noise samples) when the biome is absent.
- Why: hundreds of milliseconds to seconds of server freeze from one chat line, no permission required. Fuzzy matching widens the trigger surface: "here" matches "where", "keep" matches "deep" (DEEP_DARK), "town" matches VILLAGE.
- Fix: answer from the companion's own memory (`hasFoundStructure` / `hasSeenBiome`, already used by `handleRecall`) unless it has actually seen the target; if a real search stays, drop MINESHAFT from `searchHolders`, cut the radii (about 16 chunks / 512 blocks), and make the cooldown per player.
- Measure: no profiler bucket; time `handleLocate` with `System.nanoTime`, or watch tick time when asking "where is the nearest mineshaft" beside an explored base.
- Measured 2026-11-08 in the GameTest world (flat, so a real noise world costs more per cell): a village search that finds nothing took 19 ms at 1 ring, 56 ms at 4, 216 ms at 8, 1.1 s at 16 and 5.1 s at 32, about 4-5x per doubling, so the shipped 50 rings (placement rings, not chunks) was well over ten seconds. The other structures and every biome read 0 ms there because that world has only village and stronghold structure sets and one biome; STRONGHOLD's one-time ring computation is vanilla's lazy first-chunk-generation cost, not a per-query cost.
- Fixed: the memory-only answer was not taken, because it would remove the real locate this feature was built to give (a companion's memory records that it saw a structure type, never where). Instead `WorldQueryLocator.searchWithBudget` deepens the search (1 ring or 160 blocks, growing by half per step, capped at the old 50 rings / 3200 blocks) and stops at the first hit or once a step ends past a 30 ms budget; MINESHAFT stays, since the budget bounds it like everything else. The cooldown is now also per player (`chat/WorldQueryCooldown`), and `handleLocate` records the `scan:worldQueryLocate` profiler bucket. Contract and reasoning: `docs/IMPLEMENTATION.md`, the 2026-11-08 follow-up under "milestone 7 slice 7d: world-state query layer". The fuzzy trigger widening ("here" matching "where") is untouched and still open as a way to start a search by accident.
- Status: Fixed (9deac3c)

### F2 - `CompanionRegistry.wake` blocks on a chunk load; dimension change fans it out

- Where: `homebase/CompanionRegistry.java` `wake(ServerLevel, ChunkPos)` (94-96): `level.getChunk(x, z)` then `addRegionTicket`. Callers: `homebase/PendingCompanionCommandQueue.java` `enqueue` (36, wake at 38) from the Summon (`Dropzone.java` 424) and Home (439) payload handlers, and `homebase/CompanionCrossDimensionRecallListener.java` `onPlayerChangedDimension` (42, enqueue at 61).
- Runs: per Summon/Home click, with no server-side rate limit and no cooldown on the Companion List buttons; on every dimension change, once per owned companion whose registry entry is in another dimension, regardless of mode - the Follow-mode filter for AUTO_RECALL runs in `perform`, after the load.
- Worst case: `ServerChunkCache.getChunk(..., true)` on the main thread is a `managedBlock` wait for the load (disk read plus promotion, tens of ms; generation if the chunk never existed). N such loads land in the same tick as a portal transit. The 7 x 7 ticket area is asynchronous and expires correctly after 100 ticks.
- Why: a hitch per click; a multi-load hitch stacked on top of dimension change. The method's javadoc says it "does not wait", which is true only for entity-ticking promotion, not for the load.
- Fix: delete the `getChunk` line and rely on the ticket (it schedules the load; the queue already polls `tryGetLoaded` for 5 seconds); skip `wake` when `tryGetLoaded` is already non-null; check `Entry.mode() == FOLLOW` before enqueueing AUTO_RECALL.
- Measure: tick time on Summon of a companion parked far away; log the wall time around `getChunk`.
- Status: Fixed (16025c1, 2026-09-17). `wake` is the distance-3 ticket only; `enqueue` skips it when the companion already resolves; the ticket lifetime and the queue's polling window are one constant (`WAKE_TICKET_TIMEOUT_TICKS`, 10 s) so the window covers the disk load as well as the entity attach; the dimension-change listener enqueues only Follow-mode entries through `autoRecallCandidates`. GameTest `crossDimensionAutoRecallWakesOnlyFollowModeCompanionsRegisteredElsewhere` pins the filter (fails listing both companions without it). The freeze itself is not GameTest-visible; the live check still owed is a Summon of a companion whose chunk has unloaded, and a portal transit with companions parked at distant bases, watching tick time.

### F3 - Unguarded `getBlockEntity(activeSitePos)` in five site resolvers

- Where: `ai/mining/CompanionMiningController.java` `resolveActiveSite` (703, lookup at 710); `ai/woodcutting/CompanionWoodCuttingController.java` `resolveActiveGroveSite` (326, 332); `ai/farming/CompanionFarmingController.java` `resolveActiveFieldSite` (248, 254); `ai/fishing/CompanionFishingController.java` `resolveActiveFishingSite` (245, 251); `ai/husbandry/CompanionHusbandryController.java` `resolveActiveHusbandrySite` (401, 407). Guarded correctly in crafting, furnace, courier, and `homebase/StorageNetwork.java` `activeSite` (88). Related: `CompanionMiningController.isSafeToMine` (900) reads six neighbours of an `isAreaLoaded`-checked position without checking the neighbour's chunk.
- Runs: every other tick per active job (from `isActive` and `tick`) and from every target search.
- Worst case: `Level.getBlockEntity` / `getBlockState` on an unloaded chunk loads it synchronously. The marker's `onChunkUnloaded` unregisters the site but `activeSitePos` stays set, so the chunk is loaded from disk, dropped after its one-tick `UNKNOWN` ticket, and loaded again two ticks later. Precondition: a companion ticking near a player while its marker (work radius up to 128 blocks = 8 chunks) sits outside every player's view distance.
- Fix: `level.isAreaLoaded(sitePos, 0)` guard that keeps the state and reports "no site this pass"; `isAreaLoaded(neighbour, 0)` in `isSafeToMine`.
- Measure: view-distance 4, a marker 100 blocks from home, watch tick time and disk reads.
- Status: Fixed (92544c2, 2026-09-17). All five resolvers check `isAreaLoaded` before `getBlockEntity` and drop a claim whose chunk is not loaded like a marker that is gone (the marker's own claim record persists until `CLAIM_TIMEOUT_TICKS`, so the same companion re-claims first once the chunk is back); Husbandry's pen-queue walk and `isSafeToMine`'s six neighbour reads check the same way; every work-site payload handler in `Dropzone` resolves the client-sent position through `loadedBlockEntity`, closing the same hole from the network side (a spoofed far position was a free chunk-generation request). GameTest `jobControllersNeverLoadAChunkToResolveAClaimedSiteWhoseChunkIsNotLoaded` points each job at a site a hundred thousand blocks away and asserts no chunk was loaded and every claim dropped; with the mining guard removed it fails on the mining chunk being loaded. Live check still owed: a marker beyond view distance with the companion ticking near a player, watching disk reads and tick time.

### F4 - Structure discovery can load structure-start chunks

- Where: `social/NotableStructure.java` `fromPosition` (60) -> `getStructureWithPieceAt` -> `StructureManager.fillStartsForStructure` -> `level.getChunk(x, z, STRUCTURE_STARTS)` per referenced start chunk; called every 200 ticks per companion from `CompanionEntity.tryDiscoverStructure` (982) through `CompanionPeriodicSocialGoal`.
- Worst case: one synchronous start-chunk load when a large structure's start chunk (mineshaft, village) is outside the loaded area. Vanilla advancement location triggers do the same, so this is low.
- Fix if ever needed: skip when every referenced start chunk is not loaded, or only run while `foundStructures` is missing something.
- Status: Open

## J - The job scheduler's `isActive` path

### J1 - A blocked mining site rescans geometry plus the scout scan every other tick

- Where: `ai/mining/CompanionMiningController.java` `isActive` (82): line 97 runs `findTarget` whenever `targetPos` is null, line 107 returns `activeSitePos() != null`, so the goal never stops while a site is held; `tick` (114) returns at 149-153 when there is no target. `findTarget` (349) walks tunnel -> branch -> quarry -> free-roam scout: `TunnelGeometry.findNextUnclearedPosition`, `worksite/BranchGeometry.java` `findNextUnclearedPositionForFloor` (211) -> `scanBoxNearestFirst` (281), `QuarryGeometry.findNextUnclearedLayerPosition`, then `isFreeRoamMiningEnabled` (368, on by default because the default settings string has no toggles) -> `findScoutTarget` (735) with its own 3 ms deadline. Driven by `CompanionJobGoal.canContinueToUse` (101).
- Runs: every other tick while the held site's scan returns `BLOCKED_BY_RECENT_FAILURE` (all remaining cells failed within the 15-second `FailedTargetTracker` expiry) or `BLOCKED_BY_UNLOADED_CHUNK` (indefinitely). `resolveOrClaimSite` also `renewClaim`s each pass.
- Worst case: a branch floor at maximum settings (width 3, height 5, length 64, 4 branches) is about 8,000 positions per scan (`isAreaLoaded`, `getBlockState`, `getFluidState`, `getDestroySpeed`, two map lookups each), plus the 3 ms scout scan: roughly 1.5-3 ms per tick sustained per stuck miner.
- Why: the exact "base full of companions doing jobs" stutter the profiling pass in `IMPLEMENTATION.md` still lists; that document already notes the real fix belongs in `CompanionJobGoal` (the "optimistic isActive" attempt was reverted).
- Fix: store the scan outcome and a retry-at tick in `CompanionMiningState` keyed by site, `settingsVersion`, and floor/layer; on `BLOCKED_BY_RECENT_FAILURE` wait for the earliest failure expiry (or a 40-tick throttle), on unloaded retry every 100 ticks; let `isActive` return true cheaply while waiting and move target acquisition into `tick()`.
- Measure: `goal:CompanionJobGoal.canContinueToUse` with a branch mine whose last cells are unreachable (lava pocket).
- Measured 2026-11-09 in the GameTest world: one stuck miner (a 3 x 5 x 24 Tunnel site whose one uncleared cell is permanently failed, an iron pickaxe, the default Scout settings, no ore in range) with `isActive` called every other game tick for 300 ticks. Before: 3.1 ms per call, about 1.6 ms per game tick, which matches the estimate above. Nearly all of it was the Scout scan: with only the site scan held back it still cost 3.2 ms per call, and with only the Scout kept out it cost 0.12 ms per call for those 360 cells (a maximum Branch floor has about 8,000 cells, so roughly 20 times that if the cost per cell holds; extrapolated, not measured). After: 0.046 ms per call, 0.023 ms per game tick, about 70 times less. Not measured in a live game.
- Found while measuring: the Scout scan was not only expensive but useless. With a site held, `isStillValidTarget` judges every target by the site's task, so a Scout ore was rejected by the next `tick()` ("became invalid mid-approach" in the log) and found again by the next `isActive`, recording an ore discovery each time.
- Fixed: two rules in `CompanionMiningController`. `findTarget` returns nothing once the three site finders leave a site held, so Scout only runs for a companion that holds none. And each of the six site scans (Tunnel, single-floor Branch, Branch floor dig, Branch staircase, Quarry layer dig, Quarry staircase) sits behind a `ScanBackoff` in `CompanionMiningState`: a `BLOCKED_BY_RECENT_FAILURE` or `BLOCKED_BY_UNLOADED_CHUNK` result is not rescanned for `BLOCKED_SITE_SCAN_RETRY_TICKS` (40) game ticks, keyed on the site, its `settingsVersion`, the floor or layer, the phase, and the staircase material, with `isActive` answering true from the held site meanwhile. Two parts of the proposal were not taken: one 40-tick wait serves both outcomes instead of 100 for an unloaded chunk (that scan exits at the first unloaded cell, so it is cheap), and target acquisition stays in `isActive` rather than moving into `tick()`, since the wait already removes the repeated work. The scans have the profiler buckets `scan:miningSiteScan` and `scan:miningScoutScan`. Contract and reasoning: `docs/IMPLEMENTATION.md`, the J1 paragraph after the Quarry M6 sweep notes. GameTests: `aBlockedTunnelSiteIsNotRescannedUntilItsRetryWindowEnds` (a cell placed after the first blocked scan must not be found until the window ends, and must be found when it does), `aHeldMiningSiteNeverFallsThroughToAFreeRoamOreTarget`, and `aSettingsChangeOnABlockedMiningSiteIsScannedForAtOnce` (guards the key); the gate and the Scout guard were each removed on their own, and only the matching test failed each time. `ScanBackoffTest` covers the hold itself. The live check still owed is in `docs/DEVELOPMENT.md`, "Mining: Scout".
- Status: Fixed (d1d6c13, 2026-11-09)

### J2 - Husbandry probes every animal in a pen with no cap

- Where: `ai/husbandry/CompanionHusbandryController.java` `findNearestReachable` (605): sorts all candidates and calls `acceptIfReachable` -> `CompanionEntity.isWorkTargetReachable` -> `createProbePath` (384 nodes, 56-block region) per candidate until one passes; each failure is remembered per UUID for 15 seconds. Called from `findTarget` (423) per task type, reached from `isActive` (96) and from `findQueuedSite` for every pen in range. `countEligibleAdults` (266) runs a pen-wide `getEntities` twice per other tick during a slaughter approach.
- Worst case: 40 unreachable animals = 40 A* searches in one tick (the first 6-8 at 384 nodes until the 3 ms `PathSearchBudget` is spent, the rest at 256 - the budget degrades but never refuses), plus about 19 AABB entity queries per pen per `findTarget`, repeated after each 15-second expiry and once per pen in range. Mining caps the same loop at `MAX_REACHABILITY_CHECKS` = 5.
- Fix: cap probes per `findTarget` at 5 and mark the site unreachable-until when the cap hits; cache the adult count at target selection instead of re-querying in `isStillValidTarget`.
- Measure: `pathfind:probe:*` buckets for the husbandry caller with a fenced pen the companion cannot enter.
- Status: Fixed (91d207d, 2026-09-17). Each `findTarget` call carries a `ProbeBudget` of `MAX_REACHABILITY_PROBES_PER_SEARCH` (5) real probes shared across task types and species; in-range candidates and candidates considered while the navigation cannot search cost nothing; probed-and-failed animals still go to the failure tracker, so successive searches advance through the pen five at a time. The per-site "unreachable until" mark was deliberately not added: the failure tracker already advances the frontier, and a site-level backoff would delay finding a reachable animal beyond the nearest five. The Slaughter threshold is counted at selection and at the kill instead of on every validity check. GameTest `husbandryProbesAtMostFiveAnimalsPerSearchAndWorksThroughAnUnreachablePen`: 14 fenced-off cows, 14 probes on the first search with the cap disabled versus 5 with it, and exactly 14 across four searches. Setup lesson recorded there: the marker block two blocks from a fence is a legitimate jump perch over it. Not yet measured live; the `pathfind:probe:*` husbandry bucket is the confirmation still owed.

### J3 - One evaluation runs every enabled job's `isActive`; loss of control runs it again

- Where: `ai/work/CompanionJobGoal.java` `canUse` (95): `WorkJobScheduler.selectEligibleJob` calls `isActive` per ranked job until one says yes; `startDeparture` (135) -> `classifyLoss` (262) runs the active job's `isActive` again purely to label the reason; `higherTierJobHasWork` repeats the walk at checkpoints; `reselectImmediately` bypasses the throttle.
- Worst case: an idle companion with every job enabled runs the mining scan (3 ms), the wood scan (3 ms), the fishing and farming scans, and four storage censuses (J4) in a single tick every 40 ticks; the `id % 40` phase offsets collide once there are more than a few companions. A failed scout scan costs two full scans in one tick (`canContinueToUse` then `classifyLoss`).
- Fix: a shared per-tick scan budget like `PathSearchBudget` (or round-robin at most one expensive candidate per evaluation); cache the last `isActive` result and tick on the goal so `classifyLoss` reuses it; a negative-result backoff per job (200-600 ticks) when a job found nothing.
- Measure: `goal:CompanionJobGoal.canUse`.
- Status: In progress. Since 2026-12-11 `WorkJobBehavior.idleRecheckTicks()` gives a behavior the negative-result backoff named above: `CompanionJobGoal.hasWorkWhenChecked` skips a job that a roster check found with nothing to do until its interval is over, in the `canUse` evaluation and at checkpoints. Only Farming opts in (1200 ticks), so its whole-field scan runs once a minute instead of every 40 ticks while it is idle. The other behaviors, the shared per-tick scan budget and the `classifyLoss` re-run are still open. Not measured live.

### J4 - Storage census per idle evaluation; courier O(site chests x storehouse chests)

- Where: `ai/crafting/CompanionCraftingController.java` `isActive` (57): `WorkshopGeometry.findCraftingTable` (88, 7 x 5 x 7 reads), `StorageNetwork.sources` (93), `counts` (95); `ai/furnace/FurnaceWorkController.java` `isActive` (76): `FurnaceSiteGeometry.findStations` (103, 245 reads plus `getBlockEntity`), `sources` (126), `counts` (128), once each for Cooking and Smelting; `ai/courier/CompanionCourierController.java` `isActive` (41) -> `beginDelivery` (62) with a stock census per site and `beginHaul` (105) -> `isSupplyChest` (152), a `getBlockState` per site chest per storehouse chest. `homebase/StorageNetwork.java` `sources` (61) resolves every container through `AssignedStorage.resolveContainerAt` (25) -> vanilla `ChestBlock.getContainer(..., false)`, which runs a cat entity query per chest; `counts` (94) reads every slot.
- Runs: every 40 ticks per idle companion per enabled storage job; nothing shares the network snapshot across jobs or companions. The marker's own container lists are cached (100 ticks), the census is not.
- Worst case: 200 containers x 54 slots = 10,800 slot reads per census, times sites, times up to four jobs; courier 10 sites x 5 chests x 200 storehouse chests = 10,000 block reads per evaluation.
- Since 2026-12-10 a site's chest list is no longer bounded by the marker's 9x9x4 box: it covers the site's work area plus 4 blocks (a 16x16 Field reaches 24x24x7 blocks), so there can be several times more site chests per site than the worst case above assumes. The scan itself walks block entities per loaded chunk and is cached for 100 ticks, and chests that only the extension reaches are dropped when they stand inside a Storehouse's box, but `isSupplyChest` still runs for every listed chest, so the set in the Fix below matters a little more than before.
- Fix: memoise `sources()`/`counts()` per companion (or per owner) per game tick, invalidated with `STOREHOUSE_RESCAN_TICKS`; build one `Set<BlockPos>` of storehouse chests including double-chest partners in `beginHaul`.
- Measure: `goal:CompanionJobGoal.canUse`; add an `AiProfiler` bucket around `StorageNetwork.sources`.
- Status: Open

### J5 - Tool and rod checks rebuild the storage network with no cooldown

- Where: `ai/woodcutting/CompanionWoodCuttingController.java:96` calls `ToolSupply.hasOrCanFetch` as the first statement of `isActive`, before the cheap state checks; `homebase/ToolSupply.java` `hasOrCanFetch` (17) falls through to `StorageNetwork.findSource` (full network build plus a slot scan per container) unless `lastToolFetchTick` is set, which only happens after a fetch trip ends empty-handed. `ai/fishing/CompanionFishingController.java` `hasRodAvailable` (127) has no cooldown at all.
- Runs: wood cutting every other tick for the rest of the work stretch once the axe breaks mid-job (only `CompanionJobGoal.start()` fetches a tool; nothing restarts the goal); fishing every 40 ticks per rod-less companion.
- Worst case: about 1 ms per call with 200 containers, so 0.5 ms per tick for up to a whole 36,000-tick stretch.
- Fix: state checks before `hasOrCanFetch`; a 200-tick cooldown independent of trip outcome; on tool break, checkpoint or release so the goal restarts and `start()` fetches.
- Status: Open

### J6 - Break-time deposit check bypasses the evaluation throttle

- Where: `ai/work/CompanionJobGoal.java` `canUse` (81-83) `isOnBreak()` branch sits before the 40-tick throttle; `canContinueToUse` (105-107) repeats it while `activeJob == null`. Both call `ai/work/CompanionBreakController.java` `canAttemptDeposit` (29) -> `hasDepositWork` (33): `AssignedStorage.hasCargoToDeposit` with `isReservedCargo` (65) asking all nine behaviours per stack (farming `isReplantableSeed` (170) does an unguarded `getBlockEntity` plus seed resolve; husbandry decodes its settings string), then `StorageNetwork.hasDepositTarget` (219) -> `WorkSiteFinder.sitesNear` (every registered marker: distance, `isAreaLoaded`, `getBlockEntity`, sort).
- Runs: every other tick for the whole break (600-3,600 ticks) whenever cargo exists but no chest accepts it, so `depositAttemptedThisBreak` never flips.
- Fix: put the break branch behind the same throttle (or its own 40-tick `TickThrottle(id % 40)`); evaluate `isReservedCargo` once per distinct item.
- Status: Open

### J7 - Work settings and item-set strings are re-parsed on every read

- Where: `entity/CompanionEntity.java` `getWorkJobSettings` (1396) decodes the synced string per call; `getWorkJobWhitelist` / `getWorkJobBlacklist` (1418) -> `worksite/ItemIdSets.java` `decode` (24): `split` plus `ResourceLocation.parse` per entry into a new set; `getJobTier` (1310) splits per call.
- Hot callers: `CompanionMiningController.isMinable` (880) per ore candidate inside the scout scan; `CompanionWoodCuttingController.isChoppable` (469) per log candidate and per `isStillValidTarget`; `CompanionOpportunisticFishingGoal.isEligible` (133) before the 40-tick throttle, so every other tick for every Follow/Wander companion with fishing enabled; husbandry `isTaskEnabled` about seven times per `findTarget`; `isFreeRoamMiningEnabled` (368) inside J1's loop.
- Fix: memoise the decoded value per accessor keyed by the raw synced string; invalidate in the setters and `onSyncedDataUpdated`.
- Status: Open

### J8 - Mining logging and per-pass allocation

- Where: `ai/mining/CompanionMiningController.java`: the scan-outcome INFO lines (tunnel 434, and the branch and quarry equivalents) sample only the recurring outcomes, so every FOUND block and the approach log at 176 write a line - one per mined block plus one per repath; `resolveActiveSite` (703) builds a prefix string on every call; `tryDigTowardStuckTarget` runs a BFS of up to 400 cells x 6 reads with heavy `Bounds` allocation on every 20-tick repath while stuck.
- Fix: sample or DEBUG-level the found log; build prefixes only inside logging branches; validate BRANCH targets against the current floor box only.
- Status: Open

## G - Combat, follow, and idle goals

### G1 - Emergency retreat re-plans every goal tick

- Where: `ai/combat/CompanionEmergencyRetreatGoal.java` `attemptFlee` (84) = `CompanionThreatSensor.findEscapeDestination` (a 32-radius Monster scan plus 5 `DefaultRandomPos.getPosAway` samples) plus a budgeted `moveTo`; `tick` (114) retries it every goal tick until the move starts or `MAX_FLEE_ATTEMPTS` (20); the heal-phase re-flee (151-159) repeats it every goal tick while the consumption is active and navigation is done, with no cap; `canUse` (56) runs `countNearbyHostiles` (179, `scanThreats(10)`) every other tick below 35% health with a target, twice when combat debug is on.
- Why: fires at the heaviest moment of a fight; an airborne companion (knockback) fails `moveTo` instantly through `canUpdatePath` and repeats the whole sample two ticks later; each A* draws on the shared 3 ms budget and degrades everyone else's searches.
- Fix: check `onGround()` / `canProbePathNow()` before sampling; retry on a `TickThrottle(id % 10)`; cap the heal-phase re-flee at about 2 per bout; throttle the `canUse` scan to 10 ticks.
- Status: Fixed (b4c862b, 2026-09-17). `attemptFlee` is gated on `canPathNow()` and retried on a `TickThrottle(id % 5)`; the 20-attempt cap became a `FLEE_DEADLINE_TICKS` (40 game ticks) deadline; the heal-phase retreat is capped at `MAX_HEAL_RETREATS` (2), runs only after a flee that started has finished, and never once trapped; `canUse` scans once and reuses the count for the debug line. The every-other-tick `canUse` scan itself was deliberately left alone (eight entity sections, only below 35% health with a target). GameTests: `emergencyRetreatDoesNotSampleAnEscapeWhileAirborneAndStillTrapsAtTheDeadline` (30 samples in 60 ticks on the old loop, 0 now - verified by running the suite with the old loop temporarily restored), `emergencyRetreatStopsSamplingOnceWalledInAndStillHeals`, `emergencyRetreatStillFleesAcrossOpenGroundWithinItsSampleBudget`. Not yet measured live; `goal:CompanionEmergencyRetreatGoal.tick` in a `debugprofile` capture of a horde fight is the confirmation still owed.

### G2 - Defend Home scans at the 64-block maximum and raycasts before the home filter

- Where: `ai/combat/CompanionDefendHomeGoal.java` `getFollowDistance` (23) returns `CompanionEntity.MAX_HOME_RADIUS` (64) instead of the configured home radius (default 16). Vanilla `findTarget` then queries `Monster` in `inflate(64, 4, 64)` and `getNearestEntity` applies `TargetingConditions.test` - including a `hasLineOfSight` raycast - to every candidate before the `isWithinRestriction` check at 36 runs.
- Runs: about one canUse in five (every ~10 ticks) per Home companion with the duty on and no target, all night.
- Worst case: 40-60 monsters around a base = 40-60 raycasts per 10 ticks per companion, almost all discarded by the restriction afterwards.
- Fix: return `companion.getHomeRadius()`; pass a selector predicate through the `NearestAttackableTargetGoal` constructor so the restriction filters before line of sight (the selector runs first inside `TargetingConditions.test`).
- Status: Open

### G3 - Bed sleep scans a home-radius cube; an unreachable bed is never cleared

- Where: `ai/CompanionBedSleepGoal.java` `canContinueToUse` (85): while asleep, every 10 goal ticks (20 game ticks) `scanThreats(getHomeRadius())` (93) - `inflate` on all three axes, up to a 129-block cube - then a line-of-sight raycast per monster until one is visible; indoors none is, so every monster is raycast. `tick` (119) re-issues `moveTo` whenever navigation is done (134-139) with no attempt counter, and `canContinueToUse` returns `targetBed != null`, so an unreachable bed holds the MOVE flag (priority 8, above jobs at 9) all night and only the 30-tick navigation failure memory limits the searches. `findNearbyBed` (174) runs `PoiManager.findClosest` over the home radius every 100 ticks; POI sections for unloaded columns are read from disk.
- Fix: a small fixed wake radius (about 12) or only monsters whose target is the companion or owner; a failure counter that clears `targetBed` and sets `wakeCooldownUntilTick`.
- Status: Open

### G4 - Follow repaths on every completed slot path while the owner walks

- Where: `ai/CompanionFollowGoal.java` `canContinueToUse` (130) -> `repathIfAllowed` (169) rate-limits only the stationary case; with the owner moving, every completed 1-3 node slot path triggers `moveToFollowTarget` (190) = `createPath` on the next evaluation, on top of the 10-tick repath in `tick`. Each search is small but pays region construction, evaluator prepare, and allocations.
- Constraint: `IMPLEMENTATION.md` "Follow behavior" made the early repath immediate on purpose to cure a stop-and-go stutter, so a flat gate would regress it.
- Fix: rate-limit moving repaths to every ~4 ticks, or skip A* when the slot is an adjacent clear cell and drive `moveControl.setWantedPosition` directly.
- Status: Open

### G5 - Every hostile mob in the world gets a companion scan goal

- Where: `ai/combat/HostileTargetingListener.java` `onEntityJoinLevel` (19) adds `TargetCompanionGoal` (vanilla `NearestAttackableTargetGoal<CompanionEntity>`, mustSee) to every `Enemy` non-`NeutralMob` mob in every dimension. Its `canUse` runs about every 10 ticks per idle hostile: `getEntitiesOfClass(CompanionEntity, inflate(followRange, 4, followRange))` (zombie follow range 35) plus a line-of-sight test per companion found.
- Why: the one cost in the mod that scales with global mob count rather than companion count, including worlds with no companions and mob farms.
- Fix: early-return on a cheap "companions loaded nearby" check (a static per-level count maintained on add/remove), widen `randomInterval`, cap the search box at 16 blocks.
- Status: Open

### G6 - Kiting evaluates 15 path types every tick

- Where: `ai/combat/CompanionKitingGoal.java` `tick` (110, `requiresUpdateEveryTick`): 5 directions x `openSpaceInDirection` (153) x `LOOKAHEAD_STEPS` (3) = up to 15 `nodeEvaluator.getPathType(mob, pos)` calls per tick, each allocating a `PathfindingContext` and doing up to 27 path-type cache lookups, plus `navigation.stop()` per tick.
- Fix: evaluate the strafe every 2-3 ticks and reuse it; stop after step 1 when every direction is blocked.
- Status: Fixed (2b8e16c): steering re-scored every 3 ticks through one shared `PathfindingContext`, first fully open heading wins (3 lookups per refresh on open ground; `kitingLookAheadCostsFewPathTypeLookupsPerTick` holds it under 60 per 30 ticks against 450 before), and the look-ahead now checks the cells the companion actually walks into.

### G7 - Formation refresh every 5 ticks even when the owner is stationary

- Where: `ai/formation/FormationResolver.java` `targetFor` (63) refreshes every `GROUP_REFRESH_INTERVAL_TICKS` (37, = 5) whether or not `trail.isMoving`; `refreshGroup` (117) rescans `CompanionRegistry.ownedBy` (all entries server-wide) and validates cells through `standingPosition` (292): `WalkNodeEvaluator.getPathTypeStatic`, two collision-shape reads, `noCollision` (block and entity collisions), `containsAnyLiquid` - about 20 per follower for a far slot, up to 24 crumbs x 3 in single file.
- Fix: keep `state.targets` while the trail is not moving and the follower set is unchanged (re-validate every 40 ticks for block changes); cache the follower list per owner.
- Status: Open

### G8 - Threat scans are never shared between goals

- Where: `ai/combat/CompanionThreatSensor.java` `scanThreats` (84) is called by each goal's private sensor: Kiting (radius 24, every 10 ticks), ActiveDefense (6), EmergencyRetreat (10, 6, 32), TargetReachability (24), BedSleep (home radius), plus AssistAlly / AssistStranger `getEntitiesOfClass` (24, every 10) and the vanilla target goals. Only `canReachByMelee` is cached per tick.
- Fix: a per-companion (tick, radius) memo returning the same reading list to every goal on the same tick when the cached radius covers the request.
- Status: Fixed (2b8e16c): `CompanionEntity.sharedThreatReadings` memoises the last scan per tick and radius and hands it to every sensor asking in the same tick, narrowed by bounding-box overlap for a smaller radius (`threatScansAreSharedBetweenGoalsWithinOneTick`).

### G9 - Fishing: fake player per tick, hook packet per tick, unthrottled repath

- Where: `ai/fishing/CompanionAnglerRig.java` `tick` (66): `CompanionFakePlayer.resolve` (74, an MD5 UUID plus a `GameProfile` plus `FakePlayerFactory.get`) every rig tick; `broadcastHookPosition` (122) to every tracking player every controller tick (10 packets per second). `ai/fishing/CompanionOpportunisticFishingGoal.java` `tick` (101): `createPath` + `moveTo` whenever navigation is done (112), with no 20-tick interval (contrast `ChestTripController.readyToRepath`); a null search result is not remembered by the failure memory.
- Fix: cache the fake player per companion in the fishing state; send the hook payload on cast/caught transitions or every 5 ticks (the client cache tolerates 2 s); use `readyToRepath` in the opportunistic goal.
- Status: Open

### G10 - Hackers 'n Slashers weapon classification is uncached

- Where: `compat/hackersnslashers/HackersNSlashersWeaponClassifier.java` `isMeleeWeapon` and `occupiesBothHands`, reached through `CompanionWeapons.isMeleeWeapon` for any main hand that is not a `SwordItem` or `DiggerItem` (a mace, a trident, modded weapons), from `CompanionEntity.wieldsMeleeWeapon` (twice per fight tick), the hotbar upgrade scan, and once per hostile reading in the active-defense and last-stand scans. The other mod's `ItemHelper.isMeleeWeapon` runs `WeaponStyle.identify` (about 22 tag lookups, a registry-name split) on every call and caches no negative result. Estimated from reading the code, not measured: 5 to 10 microseconds and about 2 KB per call, roughly 0.3 ms per second per fighting companion.
- Fix: memoize `wieldsMeleeWeapon()` per companion per tick on the main-hand stack's identity, or keep a per-`Item` result in the classifier and clear it on `TagsUpdatedEvent`.
- Status: Open (found in the 2026-11-07 integration review)

### G11 - The Cleric rebuilds its spell candidate list on every call

- Where: `compat/ironsspells/IronsSpellsBridge.java` `candidates` (the Curios `spellbook` slot and both hands, `getActiveSpells`, and `AbstractSpell.getLevelFor` per matching spell, which scans the Curios slots and posts a game-bus event) runs again in every `readiness`, `canCast`, `begin`, `ticksUntilReady`, and `manaReserve` call. A Cleric at peace no longer reaches it (the heal goal stops at the hurt-ally scan and the buff goal at the threat check), but in a fight each goal still builds it two to four times per 10 ticks and `begin` repeats `select`. Estimated at 10 to 20 microseconds per build.
- Fix: build the role lists once per companion per game tick, keyed on the three source stacks and the profile, and let `canCast` hand its selection to `begin`.
- Status: Open (found in the 2026-11-07 integration review)

## C - Client and network

### C1 - Remote skin download unbounded, retried forever (client)

- Where: `client/skin/RemoteSkinCache.java` `download` (56): `NativeImage.read(in)` (74) decodes the whole HTTP stream before the 64 x 64 check, with no `Content-Length` or byte cap; `fail` (122) sets a 60-second cooldown and `textureFor` re-downloads after it, forever. The URL is owner-controlled; the server validates only scheme and host (`Dropzone.java` skin-URL handler) and a 256-character length.
- Why: runs on `Util.backgroundExecutor()` (not the render thread), but a huge image is an unbounded allocation and decode on every client that sees the companion, every minute.
- Fix: reject `getContentLengthLong()` above ~256 KB and wrap the stream in a hard cap; do not retry HTTP 4xx or wrong-size failures until the URL string changes.
- Status: Open

### C2 - Local skins re-decoded on the render thread each time Customize opens (client)

- Where: `client/gui/CompanionScreen.java` `buildCustomizeCard` (1280-1283) calls `SkinLibrary.scan()` on a per-instance `skinsScanned` flag (406); `client/skin/SkinLibrary.java` `scan` (46) -> `loadAndRegister` (116): file read, PNG decode, and `DynamicTexture` re-registration per file, synchronously on the render thread, every time the tab is opened in a new screen.
- Fix: a static scanned flag (scan at startup and on the Refresh button at 1555); rescan only when the directory listing or mtimes change.
- Status: Open

### C3 - Skin picker renders a full entity per visible cell per frame (client)

- Where: `client/gui/SkinPickerGrid.java` `renderWidget` (75): `filteredEntries()` (55) copies the list per frame; `EntityPreviewRenderer.renderRotating` (115) renders a full companion model per visible cell (about 18) per frame, each flushing the buffer source.
- Fix: filter only when the filter changes (as `ItemCandidateGrid` does); draw faces with `PlayerFaceRenderer` or cache a preview texture per skin.
- Status: Open

### C4 - Never-collect and fuel payloads uncapped; full marker resync per request

- Where: `Dropzone.java` handlers for `SetWorkSiteNeverCollectPayload` (790) and `SetWorkSiteStationFuelPayload` (807) accept `readUtf()` with the 32,767-character default (`network/SetWorkSiteNeverCollectPayload.java:18`), decode every entry, and `WorkSiteMarkerBlockEntity.setNeverCollect` (506) / `setStationFuel` (515) store the set uncapped and `syncToClients` the full NBT to every client tracking the chunk. The companion whitelist payload has the same shape, and the chip grids render one `ItemSlotCell` per entry per frame.
- Fix: `readUtf(4096)` on the four item-set payloads, a server-side cap on set size (64), and off-card widget culling in the screens.
- Status: Open

### C5 - Work-site preview mesh rebuilt per frame (client)

- Where: `client/debug/WorkSitePreviewRenderer.java` `renderGrid` (144) emitted every grid quad for every visible site each frame (a maximum branch mine was about 20k quads). Since 2026-12-27 the grid is gone: `renderOutline` emits 72 quads per piece (twelve edge beams), still rebuilt each frame.
- Fix: cache a `VertexBuffer` keyed by the marker's `settingsVersion`.
- Status: Open

### C6 - Speech bubble text re-split per frame (client)

- Where: `client/speech/SpeechBubbleRenderer.java:178` `font.split` per bubble per frame; the line is immutable per cache entry.
- Fix: cache the split lines and the max width in `ClientSpeechBubbleCache`.
- Status: Open

### C7 - Companion List request scans the registry twice, every 20 ticks per open screen

- Where: `Dropzone.java` `RequestCompanionListPayload` handler (413) -> `homebase/CompanionListing.java` `build` (27): `FormationResolver.currentSlots` and then `CompanionRegistry.ownedBy` again, each a scan of every registry entry server-wide plus `tryGetLoaded` per owned companion; the client sends it every `FORMATION_REFRESH_INTERVAL_TICKS` (20, `client/gui/CompanionListScreen.java:38`) in the formation view; no server-side rate limit. The candidates request (846) queries a 256-block cube (about 4,096 entity sections) per click.
- Fix: a short per-player cooldown on both handlers; a registry-based lookup or a smaller box for candidates.
- Status: Open

### C8 - Per-tick allocation hygiene

- `homebase/BlockAssignmentListener.java` `onServerTick` (116) allocates a translatable component and a set every server tick with nothing pending.
- `entity/CompanionEntity.java` `debugCombatLog` (2072): callers box varargs before the flag is checked.
- `entity/CompanionEntity.java` `claimedSitePositions` (1710) allocates an array per `activeWorkSitePos` call, every other tick from `CompanionJobGoal.rememberHeldSite`.
- `entity/CompanionEntity.java` `aiStep` (1545): `CompanionRegistry.refresh` marks the saved data dirty every 20 ticks per companion, so the registry file is rewritten on every autosave even when nothing changed.
- `entity/CompanionEntity.java` `pickUpItem` (1607): vanilla calls it for every item entity within reach every tick; with full cargo each call copies the stack and scans 27 slots, and with a Sophisticated Backpacks pack up to 120 more. Fixed 2026-11-07 in the integration review: a refusal opens a 20-tick retry window (`pickupRetryTick`) during which the call returns at once (`aRefusedPickupIsNotRetriedEveryTick`).
- Client: idle debug renderers begin and end empty batches every frame; `CompanionInventoryScreen` rebuilds tooltips and formats the health string per frame; auto-skin companions copy the skin list several times per frame in `SkinLibrary.pickAutoSkin`; `WorkSiteScreen` and `CompanionScreen` rebuild widgets (including geometry scans) on every scroll notch.
- Status: Open

### C9 - An open companion menu re-resolves the pack and the Curios handler every tick

- Where: `inventory/CompanionMenu.java` with `inventory/BackpackWindowHandler.java` and `inventory/LiveAccessoryHandler.java`: vanilla `broadcastChanges` reads every slot each tick, and each of the 54 backpack-window slots (active or not) and each Curios slot resolves the worn pack or the Curios capability again. Estimated from reading the code, not measured: 60 to 100 resolutions, roughly 30 microseconds and 700 short-lived objects per tick per open menu with a pack worn.
- Fix: have the window handler return an empty handler while the panel is collapsed (pass the open flag in as `scrollRow` is), and resolve the pack once per `broadcastChanges`.
- Status: Open (found in the 2026-11-07 integration review). The visibility dots' tooltips, part of the per-frame rebuilds named in C8, are cached since that review.

## Verified fine - do not re-audit unless the code changes

- `ai/pathfinding`: `PathSearchBudget` per-search node budgets and the 3 ms per-tick degrade, probe paths on their own region, the 30-tick failed-search memory, the node evaluator's path-type cache, `PathExecutionController` and `CompanionMoveControl` per-tick cost.
- `worksite/WorkSiteMarkerBlockEntity`: container-position lists cached for 100 ticks per site and shared by all companions; `renewClaim` is `setChanged()` only; `syncToClients` fires on claim, release, completion, setting, and bill-progress transitions only; no block-entity ticker. `WorkSiteRegistry` is an in-memory index, `WorkSiteFinder.sitesNear` guards `getBlockEntity`.
- All nine job approach loops use `ChestTripController.readyToRepath` (one search per 20 ticks); `ChestTripController.tick` per-tick work is a distance check and a 3 x 3 stand check.
- `CraftingRecipes` and `FurnaceRecipeIndex` are built once per `RecipeManager`; `craftOnce` runs every 30 ticks; unsatisfiable bills and failed stations back off for 600 ticks; furnace fuel lookups hit NeoForge's cached data map.
- The six `CompanionPeriodicSocialGoal`s, `CompanionBarkGoal`, and `CompanionPendingSpeechGoal` do nothing before their 200-tick throttles beyond an `instanceof` and an empty check; banter and combat-reaction scans are 8 and 12 blocks every 200 ticks.
- `DebugLifecycleListener`, `PendingCompanionCommandQueue.tick`, `ProfilingLifecycleListener`, and `FormationLifecycleListener.onPlayerTick` early-return or are O(1) per tick.
- No `SynchedEntityData` entry is written per tick; no `ItemStack`-typed entry exists. Every debug payload (path, mining, bark) is gated by a viewer set and a 5- or 20-tick interval, and path snapshots are capped at 128 nodes.
- `AiProfiler.start()` is one volatile read when profiling is off; `ProfiledWrappedGoal` wrappers are otherwise free. `callerLabel()` walks the stack only when profiling is on, which inflates the `scan:` buckets in a capture.
- Server-side payload handlers bound names, skin ids, skin URLs, personality ids, and bios; bill and stock-rule lists are capped at 12.
- `CompanionRenderer`, `SpeechBubbleRenderer` companion lookup (by cached id, not level iteration), `FishingLineRenderer`, `ItemCandidateGrid` filtering, `ScrollableTextBox` and `WrappedTextRow` splitting, `CompanionMenu` (apart from C9), and the worldgen pieces (one entity and one loot roll per piece, no server-side skin scanning).

## Vanilla facts relied on

Confirmed in the decompiled NeoForge 21.1 sources cached by ModDevGradle (`sourcesAndCompiledWithNeoForge_*_output.jar` under `.gradle/caches/neoformruntime/intermediate_results`, extracted per class with `System.IO.Compression`):

- `ServerChunkCache.getChunk(x, z, status, true)` on the main thread ends in `mainThreadProcessor.managedBlock(future::isDone)` - it blocks until the chunk is loaded or generated. `Level.getBlockState`, `getBlockEntity`, and `getChunk(x, z)` all reach it with `requireChunk = true`.
- `StructureManager.fillStartsForStructure` calls `level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS)` for every referenced start chunk, which loads it if needed.
- `ChunkGenerator.findNearestMapStructure` walks rings of placement cells out to the requested radius; `StructureCheck.checkStart` tries a synchronous storage read before the placement's frequency restriction. `BiomeSource.findClosestBiome3d` spirals over `radius / horizontalStep` steps and samples every vertical step per column until a match.
- `Mob.serverAiStep` alternates full goal-selector ticks with `tickRunningGoals(false)` by `(tickCount + id) % 2`; `GoalSelector.tick` runs `canContinueToUse` on running goals and `canUse` on eligible non-running goals in that same tick.
- `NearestAttackableTargetGoal.canUse` skips `randomInterval - 1` of every `randomInterval` calls (`reducedTickDelay(10)` = 5) and `findTarget` uses `getEntitiesOfClass` on `inflate(followRange, 4, followRange)`; `EntityGetter.getNearestEntity` applies `TargetingConditions.test` (selector, then range, then `hasLineOfSight`) to every candidate.
- `EntityGetter.getEntityCollisions` runs an entity query for any non-trivial box, so `noCollision(entity, box)` costs one entity query.
- `WalkNodeEvaluator.getPathTypeStatic(Mob, BlockPos)` allocates a `PathfindingContext` per call; on a `ServerLevel` it uses the level-wide `PathTypeCache`.
- `Mob.aiStep` runs an item-entity query and `pickUpItem` per nearby item every tick for any mob with `canPickUpLoot()`.

## Suggested order

1. F1 and F2: freezes any player can trigger, small isolated fixes.
2. J1, J2, F3: the sustained multi-companion cost at a working base.
3. J3, J4, J5, J6: the scheduler-level budget and caching, best done together since they share `StorageNetwork` and `CompanionJobGoal`.
4. G2, G1, G3, G5: goal radius and retry bounds.
5. Everything else as touched.

## Related

- `docs/IMPLEMENTATION.md`: "Profiling pass" (the remaining stutter at scale and the `debugprofile` buckets), the `MAX_SCAN_NANOS` rationale under Mining, the reverted "optimistic isActive" note, "Follow behavior" (why the early repath is immediate), and the `CompanionRegistry.wake` description under cross-dimension recall.
- `docs/ARCHITECTURE.md`: AI scheduling tables (goal priorities and flags are load-bearing for any throttle change).
- Commits `3f01e27`, `908d958`, `17568ea`, `6894c3d`: the previous performance passes; nothing in this tracker re-reports them.
