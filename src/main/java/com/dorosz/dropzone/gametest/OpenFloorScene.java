package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.dorosz.dropzone.ai.hazard.DangerZones;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class OpenFloorScene {
    static final int FLOOR_SIZE = 31;
    static final int FLOOR_Y = 1;
    static final int STAND_Y = 2;
    static final int ARROWS_CARRIED = 64;
    static final int TICKS_UNTIL_A_NEW_ZONE_IS_SEEN = DangerZones.LOOKED_FOR_EVERY_TICKS + 1;
    private static final int CLEARED_BLOCKS_ABOVE_THE_FLOOR = 9;
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int LASTS_THE_WHOLE_TEST_TICKS = 6000;

    private final GameTestHelper helper;
    private final ServerLevel level;
    private final List<Entity> cast = new ArrayList<>();
    private final List<BlockPos> props = new ArrayList<>();

    OpenFloorScene(GameTestHelper helper) {
        this.helper = helper;
        this.level = helper.getLevel();
        for (int x = 0; x <= FLOOR_SIZE; x++) {
            for (int z = 0; z <= FLOOR_SIZE; z++) {
                this.level.setBlock(helper.absolutePos(new BlockPos(x, FLOOR_Y, z)), Blocks.END_STONE.defaultBlockState(), PLACE_FLAGS);
                for (int y = STAND_Y; y < STAND_Y + CLEARED_BLOCKS_ABOVE_THE_FLOOR; y++) {
                    this.level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState(), PLACE_FLAGS);
                }
            }
        }
    }

    BlockPos at(int x, int z) {
        return this.helper.absolutePos(new BlockPos(x, STAND_Y, z));
    }

    Vec3 standingAt(int x, int z) {
        return Vec3.atBottomCenterOf(this.at(x, z));
    }

    void stand(Entity entity, int x, int z) {
        Vec3 spot = this.standingAt(x, z);
        entity.setPos(spot.x, spot.y, spot.z);
        entity.setOnGround(true);
    }

    void hold(Entity bodyPart, int x, double blocksAboveTheFloor, int z) {
        Vec3 spot = this.standingAt(x, z);
        bodyPart.setPos(spot.x, spot.y + blocksAboveTheFloor, spot.z);
    }

    @SuppressWarnings("removal")
    ServerPlayer owner(int x, int z) {
        ServerPlayer owner = this.helper.makeMockServerPlayerInLevel();
        this.stand(owner, x, z);
        return owner;
    }

    CompanionEntity swordCompanion(ServerPlayer owner, int x, int z, CombatStance stance) {
        return this.companion(owner, x, z, stance, CombatProfile.MELEE, new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY);
    }

    CompanionEntity archer(ServerPlayer owner, int x, int z, CombatStance stance) {
        return this.companion(owner, x, z, stance, CombatProfile.RANGED, new ItemStack(Items.BOW), new ItemStack(Items.ARROW, ARROWS_CARRIED));
    }

    private CompanionEntity companion(
            ServerPlayer owner, int x, int z, CombatStance stance, CombatProfile profile, ItemStack weapon, ItemStack ammunition) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(this.level);
        this.helper.assertTrue(companion != null, "companion entity creation failed");
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        companion.setProfile(profile);
        companion.getInventory().setItem(0, weapon.copy());
        companion.getInventory().setItem(1, ammunition);
        companion.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        this.stand(companion, x, z);
        this.level.addFreshEntity(companion);
        companion.setMode(CompanionMode.FOLLOW);
        companion.setStance(stance);
        companion.setOnGround(true);
        this.cast.add(companion);
        return companion;
    }

    EnderDragon dragonStandingStill(int x, int z) {
        EnderDragon dragon = this.standingStill(EntityType.ENDER_DRAGON, x, z);
        Vec3 farAbove = dragon.position().add(0.0D, 60.0D, 0.0D);
        for (Entity bodyPart : dragon.getSubEntities()) {
            bodyPart.setPos(farAbove.x, farAbove.y, farAbove.z);
        }
        return dragon;
    }

    void bedrock(int x, int blocksAboveTheFloor, int z) {
        BlockPos block = this.at(x, z).above(blocksAboveTheFloor);
        this.level.setBlock(block, Blocks.BEDROCK.defaultBlockState(), PLACE_FLAGS);
        this.props.add(block);
    }

    EnderDragon dragonSittingStillOnAPillar(int x, int z, int pillarHeight) {
        for (int rise = 0; rise < pillarHeight; rise++) {
            this.bedrock(x, rise, z);
        }
        EnderDragon dragon = this.dragonStandingStill(x, z);
        Vec3 onThePillar = this.standingAt(x, z).add(0.0D, pillarHeight, 0.0D);
        dragon.setPos(onThePillar.x, onThePillar.y, onThePillar.z);
        return dragon;
    }

    <T extends Mob> T standingStill(EntityType<T> type, int x, int z) {
        T mob = type.create(this.level);
        this.helper.assertTrue(mob != null, type + " creation failed");
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        if (mob instanceof Hoglin hoglin) {
            hoglin.setImmuneToZombification(true);
        }
        this.stand(mob, x, z);
        this.level.addFreshEntity(mob);
        this.cast.add(mob);
        return mob;
    }

    AreaEffectCloud breathCloud(int x, int z, float radius) {
        AreaEffectCloud cloud = this.cloud(x, z, radius);
        cloud.setParticle(ParticleTypes.DRAGON_BREATH);
        cloud.addEffect(new MobEffectInstance(MobEffects.HARM, 1, 1));
        return this.release(cloud);
    }

    AreaEffectCloud potionCloud(int x, int z, float radius, Holder<Potion> potion) {
        AreaEffectCloud cloud = this.cloud(x, z, radius);
        cloud.setPotionContents(new PotionContents(potion));
        return this.release(cloud);
    }

    private AreaEffectCloud cloud(int x, int z, float radius) {
        Vec3 spot = this.standingAt(x, z);
        AreaEffectCloud cloud = new AreaEffectCloud(this.level, spot.x, spot.y, spot.z);
        cloud.setRadius(radius);
        cloud.setDuration(LASTS_THE_WHOLE_TEST_TICKS);
        cloud.setRadiusPerTick(0.0F);
        return cloud;
    }

    private AreaEffectCloud release(AreaEffectCloud cloud) {
        this.level.addFreshEntity(cloud);
        this.cast.add(cloud);
        return cloud;
    }

    void add(Entity entity) {
        this.level.addFreshEntity(entity);
        this.cast.add(entity);
    }

    void remove(Entity entity) {
        entity.discard();
        this.cast.remove(entity);
        DangerZones.lookAgain(this.level);
    }

    static boolean isInside(AreaEffectCloud cloud, Entity entity) {
        if (!cloud.isAlive() || !entity.isAlive()) {
            return false;
        }
        double dx = entity.getX() - cloud.getX();
        double dz = entity.getZ() - cloud.getZ();
        return dx * dx + dz * dz <= cloud.getRadius() * cloud.getRadius()
                && entity.getBoundingBox().maxY > cloud.getBoundingBox().minY
                && entity.getBoundingBox().minY < cloud.getBoundingBox().maxY;
    }

    static double blocksFromTheMiddleOf(AreaEffectCloud cloud, Entity entity) {
        return Math.sqrt(entity.distanceToSqr(cloud.getX(), entity.getY(), cloud.getZ()));
    }

    void finish(Runnable checks) {
        try {
            checks.run();
        } finally {
            this.clear();
        }
        this.helper.succeed();
    }

    private void clear() {
        for (Entity entity : this.cast) {
            entity.discard();
        }
        this.cast.clear();
        for (BlockPos block : this.props) {
            this.level.setBlock(block, Blocks.AIR.defaultBlockState(), PLACE_FLAGS);
        }
        this.props.clear();
        DangerZones.lookAgain(this.level);
    }
}
