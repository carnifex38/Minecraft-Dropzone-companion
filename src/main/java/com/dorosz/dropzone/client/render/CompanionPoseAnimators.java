package com.dorosz.dropzone.client.render;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.dorosz.dropzone.entity.CompanionEntity;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;

public final class CompanionPoseAnimators {
    private static final List<CompanionPoseAnimator> installed = new CopyOnWriteArrayList<>();
    private static final CompanionPoseAnimator combined = new Combined();

    private CompanionPoseAnimators() {
    }

    public static CompanionPoseAnimator current() {
        return installed.isEmpty() ? CompanionPoseAnimator.NONE : combined;
    }

    public static void install(CompanionPoseAnimator animator) {
        if (!installed.contains(animator)) {
            installed.add(animator);
        }
    }

    public static void uninstall(CompanionPoseAnimator animator) {
        installed.remove(animator);
    }

    private static CompanionPoseAnimator posing(CompanionEntity companion) {
        CompanionPoseAnimator strongest = CompanionPoseAnimator.NONE;
        int strength = CompanionPoseAnimator.NOT_POSING;
        for (CompanionPoseAnimator animator : installed) {
            int candidate = animator.poseStrength(companion);
            if (candidate > strength) {
                strongest = animator;
                strength = candidate;
            }
        }
        return strongest;
    }

    private static final class Combined implements CompanionPoseAnimator {
        @Override
        public void beginFrame(CompanionEntity companion, float partialTick) {
            for (CompanionPoseAnimator animator : installed) {
                animator.beginFrame(companion, partialTick);
            }
        }

        @Override
        public boolean isPosing(CompanionEntity companion) {
            return posing(companion) != CompanionPoseAnimator.NONE;
        }

        @Override
        public int poseStrength(CompanionEntity companion) {
            return posing(companion).poseStrength(companion);
        }

        @Override
        public void poseModel(CompanionEntity companion, PlayerModel<CompanionEntity> model) {
            posing(companion).poseModel(companion, model);
        }

        @Override
        public void poseWholeBody(CompanionEntity companion, PoseStack poseStack) {
            posing(companion).poseWholeBody(companion, poseStack);
        }

        @Override
        public void translateToHand(CompanionEntity companion, ModelPart arm, PoseStack poseStack) {
            posing(companion).translateToHand(companion, arm, poseStack);
        }

        @Override
        public void offsetHeldItem(CompanionEntity companion, HumanoidArm arm, PoseStack poseStack) {
            posing(companion).offsetHeldItem(companion, arm, poseStack);
        }

        @Override
        public void orientHeldItem(CompanionEntity companion, HumanoidArm arm, PoseStack poseStack) {
            posing(companion).orientHeldItem(companion, arm, poseStack);
        }
    }
}
