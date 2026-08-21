package com.dorosz.dropzone.ai.pathfinding;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;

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
