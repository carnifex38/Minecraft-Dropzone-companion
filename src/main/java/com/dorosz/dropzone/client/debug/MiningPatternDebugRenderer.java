package com.dorosz.dropzone.client.debug;

import java.util.List;

import com.dorosz.dropzone.ai.work.mining.BranchTunnel;
import com.dorosz.dropzone.ai.work.mining.QuarryTunnel;
import com.dorosz.dropzone.ai.work.mining.StripTunnel;
import com.dorosz.dropzone.attachment.WorkSiteMarkerData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class MiningPatternDebugRenderer {
    private MiningPatternDebugRenderer() {}

    private static final float[] TRUNK_COLOR = {0.2F, 0.9F, 1.0F, 0.9F};
    private static final float[] BRANCH_COLOR = {1.0F, 0.65F, 0.15F, 0.9F};
    private static final float[] SHAFT_COLOR = {0.95F, 0.25F, 0.85F, 0.9F};

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        MiningPatternPreviewState.Snapshot snapshot = MiningPatternPreviewState.active();
        if (snapshot == null) {
            return;
        }
        WorkSiteMarkerData.MiningRules rules = snapshot.rules();
        if (rules.strategy() != WorkSiteMarkerData.MiningStrategy.STRIP && rules.strategy() != WorkSiteMarkerData.MiningStrategy.BRANCH
                && rules.strategy() != WorkSiteMarkerData.MiningStrategy.QUARRY) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.isLoaded(snapshot.markerPos())) {
            return;
        }

        BlockState signState = level.getBlockState(snapshot.markerPos());
        Direction facing = StripTunnel.excavationFacing(signState, rules);
        BlockPos origin = snapshot.markerPos().relative(facing, 1);

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        Vec3 camPos = event.getCamera().getPosition();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lines());

        switch (rules.strategy()) {
            case STRIP -> renderStrip(poseStack, consumer, camPos, origin, facing, rules);
            case QUARRY -> renderQuarry(poseStack, consumer, camPos, origin, facing, rules);
            default -> renderBranch(poseStack, consumer, camPos, origin, facing, rules);
        }

        bufferSource.endBatch();
    }

    private static void renderStrip(
            PoseStack poseStack, VertexConsumer consumer, Vec3 camPos, BlockPos origin, Direction facing, WorkSiteMarkerData.MiningRules rules
    ) {
        int rows = Math.max(1, rules.maxDistance());
        for (int advanced = 0; advanced < rows; advanced++) {
            List<BlockPos> cells = StripTunnel.crossSection(origin, facing, rules, advanced);
            drawRowBox(poseStack, consumer, cells, camPos, TRUNK_COLOR);
        }
    }

    private static void renderBranch(
            PoseStack poseStack, VertexConsumer consumer, Vec3 camPos, BlockPos origin, Direction facing, WorkSiteMarkerData.MiningRules rules
    ) {
        int trunkRows = Math.max(1, rules.maxDistance());
        int totalBranches = Math.max(0, rules.totalBranches());
        int branchFloors = Math.max(1, rules.branchFloors());

        for (int floor = 0; floor < branchFloors; floor++) {
            BlockPos floorOrigin = BranchTunnel.floorOrigin(origin, floor, rules.boreHeight());
            for (int advanced = 0; advanced < trunkRows; advanced++) {
                List<BlockPos> trunkCells = StripTunnel.crossSection(floorOrigin, facing, rules, advanced);
                drawRowBox(poseStack, consumer, trunkCells, camPos, TRUNK_COLOR);
            }

            for (int branchPairIndex = 0; branchPairIndex < totalBranches; branchPairIndex++) {
                if (!BranchTunnel.branchPairFits(rules.boreWidth(), rules.maxDistance(), branchPairIndex)) {
                    break;
                }
                int anchorRow = BranchTunnel.branchAnchorRow(rules.boreWidth(), branchPairIndex);
                for (boolean left : new boolean[] {true, false}) {
                    BlockPos branchOrigin = BranchTunnel.branchOrigin(floorOrigin, facing, anchorRow, left, rules.boreWidth());
                    Direction branchFacing = BranchTunnel.branchFacing(facing, left);
                    int branchLength = Math.max(1, rules.branchLength());
                    for (int branchRow = 0; branchRow < branchLength; branchRow++) {
                        List<BlockPos> branchCells = BranchTunnel.branchCrossSection(
                                branchOrigin, facing, branchFacing, rules.boreWidth(), rules.boreHeight(), branchRow
                        );
                        drawRowBox(poseStack, consumer, branchCells, camPos, BRANCH_COLOR);
                    }
                }
            }

            if (floor + 1 < branchFloors) {
                int shaftLevels = BranchTunnel.shaftLevelCount(rules.boreHeight());
                BlockPos shaftCenter = BranchTunnel.shaftCenter(floorOrigin, facing, rules.boreWidth(), BranchTunnel.shaftSide(floor));
                for (int depth = 0; depth < shaftLevels; depth++) {
                    // Only the entrance level (depth 0) is boreHeight tall - see MiningJobBehavior.currentBranchCells
                    // for why every level below it has to stay a single row.
                    int ringHeight = depth == 0 ? rules.boreHeight() : 1;
                    drawRowBox(poseStack, consumer, BranchTunnel.descentRing(shaftCenter, ringHeight, depth), camPos, SHAFT_COLOR);
                }
            }
        }
    }

    private static void renderQuarry(
            PoseStack poseStack, VertexConsumer consumer, Vec3 camPos, BlockPos origin, Direction facing, WorkSiteMarkerData.MiningRules rules
    ) {
        int depthLevels = Math.max(1, rules.quarryDepth());
        int rows = Math.max(1, rules.maxDistance());
        int leftSpan = StripTunnel.leftSpan(rules.boreWidth());
        int rightSpan = StripTunnel.rightSpan(rules.boreWidth());
        Direction perpendicular = facing.getClockWise();
        BlockPos shaftCenter = QuarryTunnel.shaftCenter(origin, facing, rules);

        for (int depthLevel = 0; depthLevel < depthLevels; depthLevel++) {
            // One box per layer, not per row - the two diagonal corners are enough to bound the whole
            // rectangular footprint, far cheaper than Strip/Branch's per-row boxes.
            BlockPos nearCorner = QuarryTunnel.layerFloorOf(origin, facing, depthLevel, 0).relative(perpendicular, -leftSpan);
            BlockPos farCorner = QuarryTunnel.layerFloorOf(origin, facing, depthLevel, rows - 1).relative(perpendicular, rightSpan);
            drawRowBox(poseStack, consumer, List.of(nearCorner, farCorner), camPos, TRUNK_COLOR);

            if (depthLevel + 1 < depthLevels) {
                drawRowBox(poseStack, consumer, BranchTunnel.ringPositions(shaftCenter, depthLevel), camPos, SHAFT_COLOR);
            }
        }
    }

    private static void drawRowBox(PoseStack poseStack, VertexConsumer consumer, List<BlockPos> cells, Vec3 camPos, float[] color) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos cell : cells) {
            minX = Math.min(minX, cell.getX());
            minY = Math.min(minY, cell.getY());
            minZ = Math.min(minZ, cell.getZ());
            maxX = Math.max(maxX, cell.getX());
            maxY = Math.max(maxY, cell.getY());
            maxZ = Math.max(maxZ, cell.getZ());
        }

        PoseStack.Pose pose = poseStack.last();
        float x0 = (float) (minX - camPos.x);
        float y0 = (float) (minY - camPos.y);
        float z0 = (float) (minZ - camPos.z);
        float x1 = (float) (maxX + 1 - camPos.x);
        float y1 = (float) (maxY + 1 - camPos.y);
        float z1 = (float) (maxZ + 1 - camPos.z);

        edge(pose, consumer, x0, y0, z0, x1, y0, z0, color);
        edge(pose, consumer, x1, y0, z0, x1, y0, z1, color);
        edge(pose, consumer, x1, y0, z1, x0, y0, z1, color);
        edge(pose, consumer, x0, y0, z1, x0, y0, z0, color);

        edge(pose, consumer, x0, y1, z0, x1, y1, z0, color);
        edge(pose, consumer, x1, y1, z0, x1, y1, z1, color);
        edge(pose, consumer, x1, y1, z1, x0, y1, z1, color);
        edge(pose, consumer, x0, y1, z1, x0, y1, z0, color);

        edge(pose, consumer, x0, y0, z0, x0, y1, z0, color);
        edge(pose, consumer, x1, y0, z0, x1, y1, z0, color);
        edge(pose, consumer, x1, y0, z1, x1, y1, z1, color);
        edge(pose, consumer, x0, y0, z1, x0, y1, z1, color);
    }

    private static void edge(
            PoseStack.Pose pose, VertexConsumer consumer, float x1, float y1, float z1, float x2, float y2, float z2, float[] color
    ) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dz = z2 - z1;
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length > 1.0e-4F) {
            dx /= length;
            dy /= length;
            dz /= length;
        }
        consumer.addVertex(pose, x1, y1, z1).setColor(color[0], color[1], color[2], color[3]).setNormal(pose, dx, dy, dz);
        consumer.addVertex(pose, x2, y2, z2).setColor(color[0], color[1], color[2], color[3]).setNormal(pose, dx, dy, dz);
    }
}
