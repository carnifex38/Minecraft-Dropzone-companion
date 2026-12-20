package com.dorosz.dropzone.growth.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.growth.view.GrowthTreeView.OptionState;
import com.dorosz.dropzone.growth.view.GrowthTreeView.TierState;
import com.dorosz.dropzone.social.RelationshipTier;

class GrowthTreeViewTest {
    private static final Set<GrowthLane> MELEE_LANES = EnumSet.of(GrowthLane.ALL, GrowthLane.MELEE);
    private static final Set<GrowthLane> RANGED_LANES = EnumSet.of(GrowthLane.ALL, GrowthLane.RANGED);

    private static TreeDefinition.Slot slot(GrowthLane lane, String first, String second) {
        return new TreeDefinition.Slot(lane, Optional.empty(), List.of(
                new TreeDefinition.Option(first, Optional.empty()),
                new TreeDefinition.Option(second, Optional.empty())
        ));
    }

    private static TreeDefinition.Slot offerSlot(String first, String second) {
        TreeDefinition.Offer offer = new TreeDefinition.Offer("test:keepsakes", "riddle.test");
        return new TreeDefinition.Slot(GrowthLane.ALL, Optional.empty(), List.of(
                new TreeDefinition.Option(first, Optional.of(offer)),
                new TreeDefinition.Option(second, Optional.of(offer))
        ));
    }

    private static TreeDefinition tree() {
        return new TreeDefinition("test:tree", List.of(
                new TreeDefinition.Track("combat", GrowthMeter.COMBAT_LEVEL, List.of(
                        new TreeDefinition.Tier(TreeDefinition.Unlock.atLevel(5), false, List.of(slot(GrowthLane.ALL, "test:tough", "test:fierce"))),
                        new TreeDefinition.Tier(TreeDefinition.Unlock.atLevel(10), false, List.of(
                                slot(GrowthLane.MELEE, "test:opening", "test:footing"),
                                slot(GrowthLane.RANGED, "test:draw", "test:arrows")))
                )),
                new TreeDefinition.Track("heart", GrowthMeter.BOND, List.of(
                        new TreeDefinition.Tier(TreeDefinition.Unlock.atTier(RelationshipTier.FRIEND), false, List.of(slot(GrowthLane.ALL, "test:cheerful", "test:sturdy"))),
                        new TreeDefinition.Tier(TreeDefinition.Unlock.atTier(RelationshipTier.BONDED), true, List.of(offerSlot("test:spouse", "test:sworn")))
                ))
        ));
    }

    private static GrowthTreeView view(CompanionGrowth growth, int level, RelationshipTier bond, Set<GrowthLane> lanes) {
        return GrowthTreeView.build(true, tree(), growth, new GrowthPicks.Standing(level, bond, lanes), perk -> true);
    }

    private static GrowthTreeView.TierView tier(GrowthTreeView view, String trackId, int index) {
        return view.tracks().stream().filter(track -> track.id().equals(trackId)).findFirst().orElseThrow().tiers().get(index);
    }

    @Test
    void aFreshCompanionHasNothingWaitingAndEveryTierLocked() {
        GrowthTreeView view = view(new CompanionGrowth(), 1, RelationshipTier.STRANGER, MELEE_LANES);
        assertEquals(0, view.picksWaiting());
        assertEquals(TierState.LOCKED, tier(view, "combat", 0).state());
        assertEquals(TierState.LOCKED, tier(view, "heart", 0).state());
        assertEquals(TierState.HIDDEN, tier(view, "heart", 1).state());
    }

    @Test
    void aReachedTierWaitsAndItsOptionsCanBeChosen() {
        GrowthTreeView view = view(new CompanionGrowth(), 5, RelationshipTier.STRANGER, MELEE_LANES);
        GrowthTreeView.TierView first = tier(view, "combat", 0);
        assertEquals(TierState.WAITING, first.state());
        assertEquals(1, view.picksWaiting());
        assertEquals(List.of(OptionState.AVAILABLE, OptionState.AVAILABLE), first.slots().get(0).options().stream().map(GrowthTreeView.OptionView::state).toList());
        assertEquals(Optional.of(first), view.firstWaitingTier("combat"));
    }

    @Test
    void aReachedTierBehindAnUnpickedOneIsQueuedButStillCounted() {
        GrowthTreeView view = view(new CompanionGrowth(), 10, RelationshipTier.STRANGER, MELEE_LANES);
        assertEquals(TierState.WAITING, tier(view, "combat", 0).state());
        assertEquals(TierState.QUEUED, tier(view, "combat", 1).state());
        assertEquals(2, view.picksWaiting());
        assertEquals(OptionState.QUEUED, tier(view, "combat", 1).slots().get(0).options().get(0).state());
    }

    @Test
    void aPickedTierMarksTheChosenPerkAndClosesTheOther() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("combat", 0, "test:fierce");
        GrowthTreeView view = view(growth, 5, RelationshipTier.STRANGER, MELEE_LANES);
        GrowthTreeView.TierView first = tier(view, "combat", 0);
        assertEquals(TierState.PICKED, first.state());
        assertEquals(OptionState.NOT_CHOSEN, first.slots().get(0).options().get(0).state());
        assertEquals(OptionState.PICKED, first.slots().get(0).options().get(1).state());
        assertEquals(0, view.picksWaiting());
    }

    @Test
    void aLaneTheProfileDoesNotUseIsGreyedOutAndNotChoosable() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("combat", 0, "test:tough");
        GrowthTreeView view = view(growth, 10, RelationshipTier.STRANGER, MELEE_LANES);
        GrowthTreeView.TierView second = tier(view, "combat", 1);
        assertTrue(second.slots().get(0).laneActive());
        assertFalse(second.slots().get(1).laneActive());
        assertEquals(OptionState.AVAILABLE, second.slots().get(0).options().get(0).state());
        assertEquals(OptionState.LANE_INACTIVE, second.slots().get(1).options().get(0).state());

        GrowthTreeView ranged = view(growth, 10, RelationshipTier.STRANGER, RANGED_LANES);
        assertFalse(tier(ranged, "combat", 1).slots().get(0).laneActive());
        assertEquals(OptionState.AVAILABLE, tier(ranged, "combat", 1).slots().get(1).options().get(1).state());
    }

    @Test
    void theSecretTierStaysHiddenUntilTheTierBeforeIsPickedEvenAtItsBond() {
        GrowthTreeView view = view(new CompanionGrowth(), 25, RelationshipTier.BONDED, MELEE_LANES);
        GrowthTreeView.TierView secret = tier(view, "heart", 1);
        assertEquals(TierState.HIDDEN, secret.state());
        assertTrue(secret.secret());
        assertTrue(secret.slots().get(0).options().stream().allMatch(option -> option.state() == OptionState.QUEUED && option.offer().isPresent()));
    }

    @Test
    void theSecretTierWaitsOnceTheTierBeforeIsPickedButNeverCountsAsAWaitingPick() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("heart", 0, "test:cheerful");
        GrowthTreeView view = view(growth, 25, RelationshipTier.BONDED, MELEE_LANES);
        GrowthTreeView.TierView secret = tier(view, "heart", 1);
        assertEquals(TierState.WAITING, secret.state());
        assertTrue(secret.isPickable());
        assertEquals(0, view.tracks().stream().filter(track -> track.id().equals("heart")).findFirst().orElseThrow().picksWaiting());
        assertTrue(secret.slots().get(0).options().stream().allMatch(option -> option.state() == OptionState.AVAILABLE));
        assertEquals("riddle.test", secret.slots().get(0).options().get(0).offer().orElseThrow().riddleKey());
        assertEquals("test:keepsakes", secret.slots().get(0).options().get(1).offer().orElseThrow().itemTag());
    }

    @Test
    void theSecretTierStaysLockedBelowItsBondEvenWithTheTierBeforePicked() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("heart", 0, "test:cheerful");
        GrowthTreeView.TierView secret = tier(view(growth, 25, RelationshipTier.CLOSE, MELEE_LANES), "heart", 1);
        assertEquals(TierState.LOCKED, secret.state());
        assertTrue(secret.slots().get(0).options().stream().allMatch(option -> option.state() == OptionState.LOCKED));
    }

    @Test
    void aPickedLifeBondOptionIsMarkedAndTheOtherIsNotChosen() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("heart", 0, "test:cheerful");
        growth.recordPick("heart", 1, "test:sworn");
        GrowthTreeView.TierView secret = tier(view(growth, 25, RelationshipTier.BONDED, MELEE_LANES), "heart", 1);
        assertEquals(TierState.PICKED, secret.state());
        assertEquals(OptionState.NOT_CHOSEN, secret.slots().get(0).options().get(0).state());
        assertEquals(OptionState.PICKED, secret.slots().get(0).options().get(1).state());
    }

    @Test
    void aHeartTierFollowsTheBondTier() {
        assertEquals(TierState.LOCKED, tier(view(new CompanionGrowth(), 1, RelationshipTier.ACQUAINTANCE, MELEE_LANES), "heart", 0).state());
        assertEquals(TierState.WAITING, tier(view(new CompanionGrowth(), 1, RelationshipTier.FRIEND, MELEE_LANES), "heart", 0).state());
        assertEquals(TierState.WAITING, tier(view(new CompanionGrowth(), 1, RelationshipTier.BONDED, MELEE_LANES), "heart", 0).state());
    }

    @Test
    void anUnusablePerkIsMarkedAndTheMasterSwitchDisablesEverything() {
        GrowthTreeView.TierView first = tier(
                GrowthTreeView.build(true, tree(), new CompanionGrowth(), new GrowthPicks.Standing(5, RelationshipTier.STRANGER, MELEE_LANES), perk -> !perk.equals("test:tough")),
                "combat", 0);
        assertEquals(OptionState.UNAVAILABLE, first.slots().get(0).options().get(0).state());
        assertEquals(OptionState.AVAILABLE, first.slots().get(0).options().get(1).state());

        GrowthTreeView off = GrowthTreeView.build(false, tree(), new CompanionGrowth(), new GrowthPicks.Standing(5, RelationshipTier.STRANGER, MELEE_LANES), perk -> true);
        assertEquals(OptionState.DISABLED, tier(off, "combat", 0).slots().get(0).options().get(0).state());
    }

    @Test
    void anOptionIsAvailableExactlyWhenTheServerCheckAcceptsIt() {
        for (int level = 0; level <= 12; level++) {
            for (RelationshipTier bond : RelationshipTier.values()) {
                for (Set<GrowthLane> lanes : List.of(MELEE_LANES, RANGED_LANES)) {
                    for (int picked = 0; picked <= 1; picked++) {
                        CompanionGrowth growth = new CompanionGrowth();
                        if (picked == 1) {
                            growth.recordPick("combat", 0, "test:tough");
                        }
                        GrowthPicks.Standing standing = new GrowthPicks.Standing(level, bond, lanes);
                        GrowthTreeView view = GrowthTreeView.build(true, tree(), growth, standing, perk -> true);
                        for (GrowthTreeView.TrackView track : view.tracks()) {
                            for (GrowthTreeView.TierView tier : track.tiers()) {
                                for (GrowthTreeView.SlotView slot : tier.slots()) {
                                    for (GrowthTreeView.OptionView option : slot.options()) {
                                        GrowthPicks.Result result = GrowthPicks.check(
                                                true, tree(), standing, growth, perk -> true,
                                                new GrowthPicks.Request(track.id(), tier.index(), slot.index(), option.index()));
                                        boolean selectable = option.state() == OptionState.AVAILABLE;
                                        assertEquals(result == GrowthPicks.Result.OK, selectable,
                                                track.id() + " tier " + tier.index() + " option " + option.index() + " at level " + level + " bond " + bond);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
