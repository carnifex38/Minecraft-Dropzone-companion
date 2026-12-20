package com.dorosz.dropzone.growth.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.growth.view.GrowthTreeLayout.Arrangement;
import com.dorosz.dropzone.social.RelationshipTier;

class GrowthTreeLayoutTest {
    private static final int NUMERAL_WIDTH = 12;
    private static final int CAPTION_HEIGHT = 9;
    private static final int HEADER_HEIGHT = 40;
    private static final int SMALLEST_CONTENT_WIDTH = 122;
    private static final int LARGEST_CONTENT_WIDTH = 400;

    private static TreeDefinition.Slot pair(GrowthLane lane, Optional<String> group, String first, String second) {
        return new TreeDefinition.Slot(lane, group, List.of(
                new TreeDefinition.Option(first, Optional.empty()),
                new TreeDefinition.Option(second, Optional.empty())
        ));
    }

    private static TreeDefinition.Tier single(TreeDefinition.Unlock unlock, boolean secret, String first, String second) {
        return new TreeDefinition.Tier(unlock, secret, List.of(pair(GrowthLane.ALL, Optional.empty(), first, second)));
    }

    private static TreeDefinition.Tier lanes(int level, String prefix) {
        return new TreeDefinition.Tier(TreeDefinition.Unlock.atLevel(level), false, List.of(
                pair(GrowthLane.MELEE, Optional.empty(), prefix + "m1", prefix + "m2"),
                pair(GrowthLane.RANGED, Optional.empty(), prefix + "r1", prefix + "r2"),
                pair(GrowthLane.MAGIC, Optional.empty(), prefix + "g1", prefix + "g2")
        ));
    }

    private static TreeDefinition.Tier groups(int level) {
        return new TreeDefinition.Tier(TreeDefinition.Unlock.atLevel(level), false, List.of(
                pair(GrowthLane.ALL, Optional.of("hunt"), "h1", "h2"),
                pair(GrowthLane.ALL, Optional.of("party"), "p1", "p2"),
                pair(GrowthLane.ALL, Optional.of("legacy"), "l1", "l2")
        ));
    }

    private static GrowthTreeView view() {
        TreeDefinition tree = new TreeDefinition("test:tree", List.of(
                new TreeDefinition.Track("combat", GrowthMeter.COMBAT_LEVEL, List.of(
                        single(TreeDefinition.Unlock.atLevel(5), false, "a1", "a2"),
                        lanes(10, "b"),
                        single(TreeDefinition.Unlock.atLevel(15), false, "c1", "c2"),
                        lanes(20, "d"),
                        groups(25)
                )),
                new TreeDefinition.Track("heart", GrowthMeter.BOND, List.of(
                        single(TreeDefinition.Unlock.atTier(RelationshipTier.FRIEND), false, "f1", "f2"),
                        single(TreeDefinition.Unlock.atTier(RelationshipTier.CLOSE), false, "g1", "g2"),
                        single(TreeDefinition.Unlock.atTier(RelationshipTier.BONDED), false, "h1", "h2"),
                        single(TreeDefinition.Unlock.atTier(RelationshipTier.BONDED), false, "i1", "i2"),
                        single(TreeDefinition.Unlock.atTier(RelationshipTier.BONDED), true, "j1", "j2")
                ))
        ));
        Set<GrowthLane> lanes = EnumSet.of(GrowthLane.ALL, GrowthLane.MELEE);
        return GrowthTreeView.build(true, tree, new CompanionGrowth(), new GrowthPicks.Standing(30, RelationshipTier.BONDED, lanes), perk -> true);
    }

    private static GrowthTreeLayout layout(int width) {
        return GrowthTreeLayout.compute(view(), width, NUMERAL_WIDTH, CAPTION_HEIGHT, HEADER_HEIGHT);
    }

    @Test
    void everyOptionIsPlacedOnceInsideItsBandAtEveryContentWidth() {
        for (int width = SMALLEST_CONTENT_WIDTH; width <= LARGEST_CONTENT_WIDTH; width++) {
            GrowthTreeLayout layout = layout(width);
            Set<String> seen = new HashSet<>();
            for (GrowthTreeLayout.Section section : layout.sections()) {
                for (GrowthTreeLayout.Band band : section.bands()) {
                    for (GrowthTreeLayout.Node node : band.nodes()) {
                        String key = node.trackId() + "/" + node.tierIndex() + "/" + node.slotIndex() + "/" + node.optionIndex();
                        assertTrue(seen.add(key), key + " placed twice at width " + width);
                        GrowthTreeLayout.Rect rect = node.rect();
                        assertTrue(rect.x() >= 0 && rect.right() <= width, key + " leaves the width " + width + ": " + rect);
                        assertTrue(rect.y() >= 0 && rect.bottom() <= band.height(), key + " leaves its band at width " + width + ": " + rect);
                    }
                }
            }
            assertEquals(32, seen.size(), "options placed at width " + width);
        }
    }

    @Test
    void noTwoNodesOfOneBandOverlapAndLinesStayInsideTheBand() {
        for (int width = SMALLEST_CONTENT_WIDTH; width <= LARGEST_CONTENT_WIDTH; width += 3) {
            for (GrowthTreeLayout.Section section : layout(width).sections()) {
                for (GrowthTreeLayout.Band band : section.bands()) {
                    for (int first = 0; first < band.nodes().size(); first++) {
                        for (int second = first + 1; second < band.nodes().size(); second++) {
                            assertFalse(band.nodes().get(first).rect().overlaps(band.nodes().get(second).rect()), "nodes overlap at width " + width);
                        }
                    }
                    for (GrowthTreeLayout.Line line : band.lines()) {
                        GrowthTreeLayout.Rect rect = line.rect();
                        assertTrue(rect.y() >= 0 && rect.bottom() <= band.height(), "a line leaves its band at width " + width + ": " + rect);
                        assertTrue(rect.x() >= 0 && rect.right() <= width, "a line leaves the width " + width + ": " + rect);
                    }
                    for (GrowthTreeLayout.Caption caption : band.captions()) {
                        assertTrue(caption.rect().x() >= 0 && caption.rect().right() <= width, "a caption leaves the width at " + width);
                        assertTrue(caption.rect().bottom() <= band.height());
                    }
                }
            }
        }
    }

    @Test
    void everyNodeOfARowSharesOneTopEdgeSoTheTwoTracksLineUp() {
        for (int width = SMALLEST_CONTENT_WIDTH; width <= LARGEST_CONTENT_WIDTH; width++) {
            for (GrowthTreeLayout.Section section : layout(width).sections()) {
                for (GrowthTreeLayout.Band band : section.bands()) {
                    Set<Integer> tops = new HashSet<>();
                    for (GrowthTreeLayout.Node node : band.nodes()) {
                        if (node.optionIndex() == 0) {
                            tops.add(node.rect().y());
                        }
                    }
                    assertEquals(1, tops.size(), "first options of one band at width " + width + " sit at " + tops);
                }
            }
        }
    }

    @Test
    void theTierNumeralIsCenteredOnTheRowOfNodes() {
        for (int width : new int[] {122, 190, 300}) {
            for (GrowthTreeLayout.Section section : layout(width).sections()) {
                for (GrowthTreeLayout.Band band : section.bands()) {
                    GrowthTreeLayout.Node first = band.nodes().stream().filter(node -> node.optionIndex() == 0).findFirst().orElseThrow();
                    int rowTop = first.rect().y();
                    int rowBottom = band.nodes().stream().mapToInt(node -> node.rect().bottom()).max().orElseThrow();
                    GrowthTreeLayout.Rect mark = band.marks().get(0).rect();
                    assertEquals(rowTop, mark.y(), "numeral row top at width " + width);
                    assertEquals(rowBottom, mark.bottom(), "numeral row bottom at width " + width);
                }
            }
        }
    }

    @Test
    void everyTrackGetsABoxInsideTheWidthThatHoldsItsNodesAndNeverTouchesItsNeighbour() {
        for (int width = SMALLEST_CONTENT_WIDTH; width <= LARGEST_CONTENT_WIDTH; width++) {
            for (GrowthTreeLayout.Section section : layout(width).sections()) {
                List<GrowthTreeLayout.Header> boxes = section.headers();
                for (int index = 0; index < boxes.size(); index++) {
                    GrowthTreeLayout.Rect box = boxes.get(index).rect();
                    assertTrue(box.x() >= 0 && box.right() <= width, "box " + index + " inside the width " + width);
                    assertEquals(HEADER_HEIGHT, box.height());
                    if (index > 0) {
                        assertTrue(boxes.get(index - 1).rect().right() < box.x(), "boxes apart at width " + width);
                    }
                    for (GrowthTreeLayout.Band band : section.bands()) {
                        for (GrowthTreeLayout.Node node : band.nodes()) {
                            if (node.trackId().equals(boxes.get(index).trackId())) {
                                assertTrue(node.rect().x() >= box.x() + GrowthTreeLayout.BOX_PAD - 1, "node clear of the left edge at width " + width);
                                assertTrue(node.rect().right() <= box.right() - GrowthTreeLayout.BOX_PAD + 1, "node clear of the right edge at width " + width);
                            }
                        }
                        for (GrowthTreeLayout.Mark mark : band.marks()) {
                            if (mark.trackId().equals(boxes.get(index).trackId())) {
                                assertTrue(mark.rect().x() >= box.x() && mark.rect().right() <= box.right(), "numeral inside its box at width " + width);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void aRoomyCanvasDrawsTheTwoTracksSideBySideWithTheLargestNodes() {
        GrowthTreeLayout layout = layout(300);
        assertEquals(Arrangement.SIDE_BY_SIDE, layout.config().arrangement());
        assertEquals(24, layout.config().nodeSize());
        assertFalse(layout.config().verticalPairs());
        assertEquals(1, layout.sections().size());
        assertEquals(2, layout.sections().get(0).headers().size());
        assertEquals(5, layout.sections().get(0).bands().size());
        for (int tier = 0; tier < 5; tier++) {
            GrowthTreeLayout.Band band = layout.sections().get(0).bands().get(tier);
            assertTrue(band.holds("combat", tier), "combat tier " + tier + " shares band " + tier);
            assertTrue(band.holds("heart", tier), "heart tier " + tier + " shares band " + tier);
        }
    }

    @Test
    void aNarrowCanvasStacksTheTracksAndFinallyStacksTheOptionsOfEachPair() {
        GrowthTreeLayout stacked = layout(190);
        assertEquals(Arrangement.STACKED, stacked.config().arrangement());
        assertEquals(2, stacked.sections().size());
        assertEquals(5, stacked.sections().get(0).bands().size());
        assertEquals(5, stacked.sections().get(1).bands().size());

        GrowthTreeLayout smallest = layout(SMALLEST_CONTENT_WIDTH);
        assertEquals(Arrangement.STACKED, smallest.config().arrangement());
        assertTrue(smallest.config().verticalPairs());
        assertEquals(18, smallest.config().nodeSize());
    }

    @Test
    void theNodeSizeNeverShrinksAsTheCanvasGrows() {
        int previousRank = GrowthTreeLayout.CONFIGS.size();
        for (int width = SMALLEST_CONTENT_WIDTH; width <= LARGEST_CONTENT_WIDTH; width++) {
            int rank = GrowthTreeLayout.CONFIGS.indexOf(layout(width).config());
            assertTrue(rank <= previousRank, "a wider canvas must not pick a lower-ranked arrangement at width " + width);
            previousRank = rank;
        }
    }

    @Test
    void aForkedBandHasACaptionAndTwoSpineSegmentsPerSlotAndASingleBandHasOneTrunk() {
        GrowthTreeLayout layout = layout(300);
        GrowthTreeLayout.Band fork = layout.sections().get(0).bands().get(1);
        assertEquals(3, fork.captions().size());
        for (int slot = 0; slot < 3; slot++) {
            int slotIndex = slot;
            assertEquals(2, fork.lines().stream().filter(line -> line.trackId().equals("combat") && line.slotIndex() == slotIndex).count());
        }
        GrowthTreeLayout.Band single = layout.sections().get(0).bands().get(2);
        assertEquals(0, single.captions().size());
        assertEquals(2, single.lines().size());
        assertTrue(single.lines().stream().allMatch(GrowthTreeLayout.Line::isTrunk));
    }

    @Test
    void theFirstTierHasNoLineAboveItsNodesAndTheLastNoneBelow() {
        GrowthTreeLayout layout = layout(300);
        GrowthTreeLayout.Band first = layout.sections().get(0).bands().get(0);
        GrowthTreeLayout.Band last = layout.sections().get(0).bands().get(4);
        int firstNodeCenter = first.nodes().get(0).rect().centerY();
        assertTrue(first.lines().stream().filter(line -> line.trackId().equals("heart")).allMatch(line -> line.rect().y() >= firstNodeCenter - 1));
        assertTrue(last.lines().stream().filter(line -> line.trackId().equals("heart")).allMatch(line -> line.rect().bottom() <= last.nodes().get(last.nodes().size() - 1).rect().centerY() + 1));
    }

    @Test
    void everyTierRowSitsAtLeastThirtyTwoUnitsFromTheNext() {
        for (int width : new int[] {LARGEST_CONTENT_WIDTH, 300, SMALLEST_CONTENT_WIDTH}) {
            for (GrowthTreeLayout.Section section : layout(width).sections()) {
                List<GrowthTreeLayout.Band> bands = section.bands();
                for (int index = 0; index + 1 < bands.size(); index++) {
                    GrowthTreeLayout.Band above = bands.get(index);
                    GrowthTreeLayout.Band below = bands.get(index + 1);
                    int lowestAbove = above.nodes().stream().mapToInt(node -> node.rect().bottom()).max().orElseThrow();
                    int highestBelow = below.nodes().stream().mapToInt(node -> node.rect().y()).min().orElseThrow();
                    int gap = above.height() - lowestAbove + highestBelow;
                    assertTrue(gap >= 32, "tiers " + index + " and " + (index + 1) + " are only " + gap + " units apart at width " + width);
                }
            }
        }
    }

    @Test
    void theTotalHeightAddsTheHeadersAndEveryBand() {
        GrowthTreeLayout layout = layout(300);
        int expected = HEADER_HEIGHT + layout.sections().get(0).bands().stream().mapToInt(GrowthTreeLayout.Band::height).sum();
        assertEquals(expected, layout.height());
        GrowthTreeLayout stacked = layout(160);
        int stackedExpected = 0;
        for (GrowthTreeLayout.Section section : stacked.sections()) {
            stackedExpected += HEADER_HEIGHT + section.bands().stream().mapToInt(GrowthTreeLayout.Band::height).sum();
        }
        assertEquals(stackedExpected, stacked.height());
    }
}
