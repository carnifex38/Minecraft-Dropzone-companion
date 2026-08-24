package com.dorosz.dropzone.ai.pathfinding;

import java.util.Map;
import java.util.WeakHashMap;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;
import com.google.common.collect.ImmutableSet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Installs CompanionNodeEvaluator instead of vanilla WalkNodeEvaluator (adds gap-jump candidate
 * edges - see that class), broadcasts a debug path payload each tick a path is active when
 * path-debug is toggled on (/dropzone debugpath), and drives a PathExecutionController each
 * tick to physically carry the mob across any gap-jump edge the path contains - vanilla's own
 * path-following (MoveControl nudging toward the next node) assumes adjacent nodes and can't do
 * that on its own.
 *
 * Known limitation: debug payload sending only works when this process's physical side is
 * CLIENT (i.e. singleplayer/integrated server, our only test target right now), guarded below.
 * A genuine dedicated server would need the payload type registered from common (not
 * Dist.CLIENT-gated) code to send correctly - revisit if/when real dedicated-server multiplayer
 * testing starts.
 */
public class CompanionPathNavigation extends GroundPathNavigation {
    private final PathExecutionController executionController;

    /**
     * Peter's own report: near an edge overhang, or mid-jump over a gap, the companion's
     * follow/chase target would occasionally reflect a genuinely airborne (or barely-off-the-
     * ledge) snapshot of whoever it was pathing toward - visible via the debug path's own green
     * "target" marker landing on the floor of a gap below, rather than the ledge the target was
     * actually standing on. Root cause, confirmed by reading real vanilla source directly: both
     * FollowOwnerGoal.tick() and MeleeAttackGoal.tick()/checkAndPerformAttack() ultimately call
     * PathNavigation.moveTo(Entity, double) / .createPath(Entity, int) on their own ~10-tick
     * (0.5s) recompute throttle - real vanilla createPath(Entity, int) targets that entity's raw,
     * unmodified blockPosition(), no smoothing at all. A snapshot taken during exactly the half
     * second a player happens to be airborne (jumping a gap, leaning over a ledge) reads as
     * "they went down," even though they're still standing right where they started, or about to
     * land right back near it.
     *
     * Fixed by remembering each target entity's own last position where Entity.onGround() (real,
     * generic - true for any entity, including a player) was true, and using THAT instead of the
     * live position whenever the entity is currently airborne - "the closest block they're on,"
     * per Peter's own framing, rather than a possibly-transient mid-air snapshot. Keyed by entity
     * (not just the owner) since MeleeAttackGoal calls the exact same real methods to chase a
     * combat target - the identical staleness risk applies to a jumping hostile too, and this fix
     * benefits both for free. A WeakHashMap so a despawned/unloaded target's own remembered
     * position doesn't leak forever.
     */
    private final Map<Entity, BlockPos> lastGroundedTargetPos = new WeakHashMap<>();

    public CompanionPathNavigation(Mob mob, Level level) {
        super(mob, level);
        // createPathFinder() already ran (called from PathNavigation's own constructor, above),
        // so this.nodeEvaluator is a CompanionNodeEvaluator with its own JumpFailureTracker
        // already constructed - pull that same instance out so the execution controller reports
        // failures into the exact tracker the evaluator reads from. See the comment on
        // CompanionNodeEvaluator.failureTracker for why it isn't passed in the other direction.
        JumpFailureTracker failureTracker = ((CompanionNodeEvaluator) this.nodeEvaluator).failureTracker();
        this.executionController = new PathExecutionController(mob, failureTracker);

        // Vanilla sizes the search's node budget off Attributes.FOLLOW_RANGE alone (x16), tuned
        // for its own ~8-candidate-per-node branching factor. CompanionNodeEvaluator appends up
        // to 16 more jump candidates per node on top of that, so the same budget covers
        // proportionally less effective search depth now - give it real headroom for a genuinely
        // complex, branching obstacle course rather than risk it giving up early. This is
        // separate from FOLLOW_RANGE itself deliberately: that value has other jobs (bounding the
        // search region's radius, later combat targeting range) that don't need to scale just
        // because this evaluator got heavier.
        this.setMaxVisitedNodesMultiplier(3.0F);
    }

    /**
     * Full reimplementation of real vanilla PathNavigation.createPath(Entity, int) (verified
     * against its actual decompiled body: `return this.createPath(ImmutableSet.of(
     * entity.blockPosition()), 16, true, accuracy);`) rather than calling super and adjusting
     * after the fact - by the time super would return, the raw (possibly airborne) position has
     * already been baked into the search, too late to substitute. Every other part of the real
     * body (regionOffset=16, offsetUpward=true) is kept exactly as vanilla has it; only the
     * target position source changes - see lastGroundedTargetPos's own doc comment for why.
     */
    @Override
    public Path createPath(Entity entity, int accuracy) {
        return this.createPath(ImmutableSet.of(this.stableTargetPos(entity)), 16, true, accuracy);
    }

    /** @return entity's own current position if it's actually standing on solid ground right
     *  now, otherwise the last position it WAS grounded at (falling back to the live position if
     *  we've never seen it grounded at all yet, e.g. right after it spawned already airborne). */
    private BlockPos stableTargetPos(Entity entity) {
        if (entity.onGround()) {
            BlockPos pos = entity.blockPosition();
            this.lastGroundedTargetPos.put(entity, pos);
            return pos;
        }
        BlockPos remembered = this.lastGroundedTargetPos.get(entity);
        return remembered != null ? remembered : entity.blockPosition();
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new CompanionNodeEvaluator();
        this.nodeEvaluator.setCanPassDoors(true);
        this.nodeEvaluator.setCanOpenDoors(true);
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
    }

    @Override
    public void tick() {
        super.tick();

        Path path = this.getPath();
        boolean jumpFailed = this.executionController.tick(path);
        if (jumpFailed) {
            // Forces FollowOwnerGoal (or whatever goal is driving this) to compute a genuinely
            // fresh path on its next recalc, rather than continuing to steer toward a target it
            // just proved it can't reach - without this, a jump that looks fine on paper but
            // isn't reliable in practice would just get retried forever.
            this.stop();
        }

        if (DebugSettings.isPathDebugEnabled() && FMLEnvironment.dist.isClient() && path != null) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    this.mob,
                    CompanionPathDebugPayload.of(this.mob.getId(), path, this.getMaxDistanceToWaypoint())
            );
        }
    }
}
