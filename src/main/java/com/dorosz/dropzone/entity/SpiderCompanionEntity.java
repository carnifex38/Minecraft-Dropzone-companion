package com.dorosz.dropzone.entity;

import com.dorosz.dropzone.ai.pathfinding.SpiderCompanionNavigation;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SpiderCompanionEntity extends CompanionEntity {
    public static final int DEFAULT_TINT = 0xFFFFFF;

    private static final EntityDataAccessor<Byte> DATA_CLIMBING_FLAGS =
            SynchedEntityData.defineId(SpiderCompanionEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_TINT =
            SynchedEntityData.defineId(SpiderCompanionEntity.class, EntityDataSerializers.INT);

    public SpiderCompanionEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CLIMBING_FLAGS, (byte) 0);
        builder.define(DATA_TINT, DEFAULT_TINT);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new SpiderCompanionNavigation(this, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            boolean climbing = this.horizontalCollision || this.isControlledWallDescent();
            this.setClimbing(climbing);
            if (climbing && this.getDeltaMovement().y < 0.0D) {
                this.resetFallDistance();
            }
        }
    }

    @Override
    public boolean onClimbable() {
        return this.isClimbing();
    }

    public boolean isClimbing() {
        return (this.entityData.get(DATA_CLIMBING_FLAGS) & 1) != 0;
    }

    public void setClimbing(boolean climbing) {
        byte flags = this.entityData.get(DATA_CLIMBING_FLAGS);
        this.entityData.set(DATA_CLIMBING_FLAGS, climbing ? (byte) (flags | 1) : (byte) (flags & -2));
    }

    public int getTint() {
        return this.entityData.get(DATA_TINT);
    }

    public void setTint(int tint) {
        this.entityData.set(DATA_TINT, Mth.clamp(tint, 0, 0xFFFFFF));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("SpiderTint", this.getTint());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setTint(tag.contains("SpiderTint") ? tag.getInt("SpiderTint") : DEFAULT_TINT);
    }

    private boolean isControlledWallDescent() {
        if (this.onGround() || !(this.getNavigation() instanceof SpiderCompanionNavigation navigation)
                || !navigation.isDescendingTowardTarget()) {
            return false;
        }
        AABB wallProbe = this.getBoundingBox().deflate(0.0D, 0.05D, 0.0D).inflate(0.12D, 0.0D, 0.12D);
        return this.level().getBlockCollisions(this, wallProbe).iterator().hasNext();
    }

    @Override
    public boolean usesHumanoidAppearance() {
        return false;
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 movementMultiplier) {
        if (!state.is(Blocks.COBWEB)) {
            super.makeStuckInBlock(state, movementMultiplier);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.SPIDER_STEP, 0.15F, 1.0F);
    }
}
