package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/**
 * M2: adds straight-line gap-jump candidates - including ones that also drop down within the
 * mob's safe-fall envelope, letting a jump double as a shortcut across a gap whose far side is
 * lower, not just same-height hops - on top of vanilla's own walk/diagonal/ascend/fall graph
 * (super.getNeighbors() runs first and is left untouched - we only append).
 *
 * Search-time validity here is deliberately a cheap approximation (landing-spot safety via the
 * same PathType/malus system vanilla itself uses, plus a straight-line headroom check) - NOT
 * the real projectile arc. That's because the real solver (LongJumpUtil, see
 * PathExecutionController) reads the mob's actual live position, which during a hypothetical
 * graph search is wherever the mob really is right now, not the candidate node being evaluated -
 * so it physically cannot be used here. The authoritative jump-or-not decision happens at
 * execution time when the mob is really standing at the takeoff point; this only needs to keep
 * the search from proposing obviously-impossible jumps (through walls, into hazards).
 */
public class CompanionNodeEvaluator extends WalkNodeEvaluator {
    /** Straight-line landing distances tried per direction - i.e. jumps over 1-2 blocks of gap. */
    private static final int[] JUMP_LANDING_DISTANCES = {2, 3};
    /**
     * All 8 surrounding directions (N/S/E/W plus the 4 diagonals) as {dx, dz} unit steps - NOT
     * Direction.Plane.HORIZONTAL, which is cardinal-only. Floating-island/parkour-style courses
     * are routinely arranged diagonally relative to each other, not in neat straight lines; a
     * cardinal-only search simply never considers a diagonal hop as an option at all, which was
     * forcing worse (or outright broken) routes through clusters of platforms like that.
     */
    private static final int[][] JUMP_DIRECTIONS = {
            {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}
    };
    /**
     * Flat cost added on top of a jump landing's own terrain malus, so A* only prefers jumping
     * over an existing safe route (e.g. a built staircase) when the walking alternative is a
     * genuinely longer detour - not merely tied or slightly shorter. Mirrors Baritone's own
     * MovementParkour, which likewise never lets a jump cost less than walking the same
     * distance would (see costFromJumpDistance there, plus a flat jumpPenalty on top).
     *
     * An earlier version of this evaluator applied this to a shared, position-keyed Node object
     * (the same one vanilla's own walk-search would use for that tile) - which first caused a
     * cameFrom cycle (fixed by also requiring `!candidate.closed`, see below), and then, once
     * that was fixed, was found to be quietly corrupting completely ordinary walking: a plain
     * corridor tile that also happened to be a valid jump-landing candidate from some other
     * angle would get permanently cost-tagged with this bonus, even for the ordinary walk-edges
     * that later passed straight through it - a whole safe, intended walking route showed up as
     * artificially "8.00" per step instead of "0.00". Fixed by never touching the shared cache
     * for jump candidates at all (see tryGapJumpCandidate) - this bonus is now only ever applied
     * to a private Node instance nothing else can read.
     *
     * 3.0F wasn't enough in practice: it only needs to outweigh whatever the walking detour
     * would have cost, and a diagonal corner-cut jump saves relatively little raw distance over
     * walking the same corner - so a marginal, genuinely-unnecessary jump (cutting one corner of
     * an otherwise complete safe route that was sitting right there) still won under the old
     * value. Raised well past what a small detour could plausibly cost, so jumping only wins
     * when there's a real reason (the walking alternative is a substantially longer way around,
     * or there isn't one at all - a flat additive cost like this can never rule out a jump that's
     * the *only* route, since there's nothing cheaper to lose to).
     *
     * Scaled by the jump's actual real-world distance (not the flat 8.0F this used to be) so
     * that when more than one valid jump is available, the search prefers the shorter, more
     * reliable one over a longer, riskier one instead of treating them as interchangeable -
     * longer jumps (especially diagonals, which for the same JUMP_LANDING_DISTANCES value cover
     * meaningfully more real ground than the equivalent cardinal jump: a distance-3 diagonal is
     * an actual ~4.24-block hop, not 3) are inherently less likely to land cleanly.
     */
    private static final float JUMP_EXTRA_MALUS_PER_BLOCK = 3.0F;

    // Owned here (not injected) so field initialization can't race CompanionPathNavigation's own
    // construction - createPathFinder() runs during PathNavigation's superclass constructor,
    // before CompanionPathNavigation's own fields are set up, so it can't hand us anything from
    // itself yet. CompanionPathNavigation instead pulls this same instance back out via
    // failureTracker() once its own constructor resumes, so both sides share one tracker.
    private final JumpFailureTracker failureTracker = new JumpFailureTracker();

    public JumpFailureTracker failureTracker() {
        return this.failureTracker;
    }

    @Override
    public int getNeighbors(Node[] neighbors, Node node) {
        int count = super.getNeighbors(neighbors, node);
        return appendGapJumpNeighbors(neighbors, count, node);
    }

    private int appendGapJumpNeighbors(Node[] neighbors, int count, Node node) {
        for (int[] direction : JUMP_DIRECTIONS) {
            for (int distance : JUMP_LANDING_DISTANCES) {
                if (count >= neighbors.length) {
                    return count;
                }
                int x = node.x + direction[0] * distance;
                int z = node.z + direction[1] * distance;
                Node candidate = tryGapJumpCandidate(node, x, z);
                if (candidate != null) {
                    neighbors[count++] = candidate;
                }
            }
        }
        return count;
    }

    @Nullable
    private Node tryGapJumpCandidate(Node from, int x, int z) {
        // Only worth considering as a jump if there's actually a gap - i.e. at least one
        // intermediate step lacks normal walkable footing. Without this, a straight-line jump
        // costs exactly the same as walking the same distance one step at a time (same total
        // Euclidean distance, same 0 malus on flat ground - there's no separate "jump tax" any
        // more, see the costMalus comment below for why not), so on ordinary flat terrain A*
        // would arbitrarily pick jumping over walking about half the time. That's exactly what
        // "jumps a lot for no reason on flat ground" turned out to be.
        if (!hasGap(from.x, from.y, from.z, x, from.y, z)) {
            return null;
        }
        if (!isArcRoughlyClear(from.x, from.y, from.z, x, from.y, z)) {
            return null;
        }

        // Search downward from takeoff height for the first real floor, same-Y first - this is
        // what makes a jump also work as a shortcut across a gap that drops down on the far
        // side (a plain gap-jump alone only ever considered a landing at the exact same Y,
        // missing any edge where the far side is lower even though it's a perfectly safe drop).
        // Mirrors vanilla's own WalkNodeEvaluator.tryFindFirstGroundNodeBelow: stop scanning at
        // the FIRST non-open position, whatever it is - if it's real ground, that's the
        // landing; if it's blocked/hazardous, the whole candidate is invalid (there's solid
        // matter in the way, not a clean drop, so a deeper Y isn't reachable by falling either).
        // Bounded by mob.getMaxFallDistance() (CompanionEntity pins this to a real 3-block
        // safe-fall constant, not vanilla's combat-target-scaled default) so this can never
        // propose a drop that risks real fall damage - PathExecutionController's fall-distance
        // reset is a second, independent safety net on top of this, not a substitute for it.
        BlockPos fromPos = new BlockPos(from.x, from.y, from.z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int maxDrop = this.mob.getMaxFallDistance();
        for (int dy = 0; dy <= maxDrop; dy++) {
            int y = from.y - dy;
            PathType landingType = getPathTypeStatic(this.currentContext, pos.set(x, y, z));
            if (landingType == PathType.OPEN) {
                continue; // still nothing but air here - keep scanning down
            }

            // The landing spot must be genuine solid-ground PathType.WALKABLE - NOT merely
            // "non-negative malus", which PathType.OPEN also satisfies (its malus is 0.0,
            // identical to WALKABLE) despite OPEN specifically meaning "no floor directly
            // here, this position is still open air, you'd keep falling". A previous version
            // only checked malus >= 0 and could accept a landing that was actually mid-air with
            // no real ground nearby, sending the mob off into a long, sometimes-lethal fall
            // instead of a controlled hop. This check alone can't be the only safety net
            // though - see the live ground check in PathExecutionController right before the
            // jump actually commits, which catches this class of problem regardless of source.
            if (landingType != PathType.WALKABLE) {
                return null; // blocked/hazardous - solid matter in the way, don't scan past it
            }

            // A jump that recently failed to land near its intended target gets skipped for a
            // while, forcing the search to look for a different route instead of proposing the
            // exact same unreliable edge again on the very next recompute (see
            // JumpFailureTracker and PathExecutionController for where failures get recorded).
            // This is checked per-exact-landing (not the whole from/x/z family), since a
            // same-Y hop and a drop-shortcut to the same column are genuinely different edges -
            // if this SPECIFIC landing failed, that's real ground right here (just confirmed
            // above), so there's nothing deeper to fall through to instead.
            BlockPos to = new BlockPos(x, y, z);
            if (this.failureTracker.isRecentlyFailed(fromPos, to)) {
                return null;
            }

            // 3D real distance (including the drop, not just horizontal) so a jump that also
            // falls further costs proportionately more - same reasoning as the horizontal-only
            // scaling this replaces, extended to the vertical component a descending shortcut
            // adds. Keeps the search from dropping further than it needs to when a shallower
            // landing was also available (it wouldn't be, by construction - this loop always
            // finds the shallowest one first - but on ties elsewhere in the graph, a shorter
            // real hop should still look cheaper than a longer one).
            double dx = x - from.x;
            double dz = z - from.z;
            double realDistance = Math.sqrt(dx * dx + dz * dz + (double) dy * dy);
            float malus = this.mob.getPathfindingMalus(landingType) + JUMP_EXTRA_MALUS_PER_BLOCK * (float) realDistance;
            if (malus < 0.0F) {
                return null;
            }

            // Deliberately a brand-new, private Node - NOT this.getNode(x,y,z) (vanilla's own
            // shared, position-keyed cache). See the JUMP_EXTRA_MALUS comment above for why:
            // that cache is read by every edge into this position, including vanilla's own
            // ordinary walk/diagonal edges through the exact same tile, so writing a
            // jump-specific cost onto it leaked into completely unrelated normal walking.
            //
            // This does mean a tile that's both a legitimate jump landing AND separately
            // reachable by ordinary walking no longer shares one object between the two routes,
            // so A* can't directly tie-break "walk there" against "jump there" AT that one
            // tile. That's fine: this node's own onward neighbors still resolve through the
            // real shared cache (see WalkNodeEvaluator.getNeighbors, which calls getNode() for
            // its own candidates), so the search still finds the truly cheapest route to the
            // actual target - this only costs a small, bounded amount of redundant exploration
            // at that single tile, not correctness. It also means the `!candidate.closed`
            // cameFrom-cycle guard from the earlier freeze fix is no longer reachable here at
            // all: a fresh object every call, never cached or revisited, structurally cannot be
            // part of a cycle - there's no prior state for a later edge to loop back to.
            Node candidate = new Node(x, y, z);
            candidate.type = landingType;
            candidate.costMalus = malus;
            return candidate;
        }

        return null; // no real floor found within the safe-fall envelope
    }

    /**
     * True if at least one intermediate step between takeoff and landing lacks normal solid
     * walkable footing (an open drop, a hazard, anything not exactly PathType.WALKABLE) - i.e.
     * there's a real reason to jump rather than just walk straight across.
     */
    private boolean hasGap(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        int steps = Math.max(Math.abs(toX - fromX), Math.abs(toZ - fromZ));
        for (int i = 1; i < steps; i++) {
            int ix = fromX + (toX - fromX) * i / steps;
            int iz = fromZ + (toZ - fromZ) * i / steps;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(ix, fromY, iz);
            if (getPathTypeStatic(this.currentContext, pos) != PathType.WALKABLE) {
                return true;
            }
        }
        return false;
    }

    private boolean isArcRoughlyClear(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        int steps = Math.max(Math.abs(toX - fromX), Math.abs(toZ - fromZ));
        for (int i = 1; i < steps; i++) {
            int ix = fromX + (toX - fromX) * i / steps;
            int iz = fromZ + (toZ - fromZ) * i / steps;
            for (int dy = 1; dy <= 2; dy++) {
                BlockPos p = new BlockPos(ix, fromY + dy, iz);
                if (!this.currentContext.getBlockState(p).getCollisionShape(this.currentContext.level(), p).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }
}
