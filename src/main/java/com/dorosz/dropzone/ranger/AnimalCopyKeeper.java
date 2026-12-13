package com.dorosz.dropzone.ranger;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public final class AnimalCopyKeeper {
    public static final int RETURN_DELAY_TICKS = 2400;
    static final int CHECK_INTERVAL_TICKS = 20;
    private static final int PLACEMENT_ATTEMPTS = 12;
    private static final String COPY_KEY = "DropzoneAnimalCopy";
    private static final String COMPANION_KEY = "Companion";
    private static final String FINGERPRINT_KEY = "Fingerprint";

    private AnimalCopyKeeper() {}

    public static boolean isCopy(Entity entity) {
        return entity instanceof Mob && entity.getPersistentData().contains(COPY_KEY, Tag.TAG_COMPOUND);
    }

    public static Optional<UUID> companionIdOf(Entity copy) {
        if (!isCopy(copy)) {
            return Optional.empty();
        }
        CompoundTag marker = copy.getPersistentData().getCompound(COPY_KEY);
        return marker.hasUUID(COMPANION_KEY) ? Optional.of(marker.getUUID(COMPANION_KEY)) : Optional.empty();
    }

    static CompanionEntity findCompanion(Mob copy, UUID companionId) {
        return copy.level() instanceof ServerLevel level && level.getEntity(companionId) instanceof CompanionEntity found && found.isAlive() ? found : null;
    }

    public static Optional<CompanionEntity> claimingCompanion(ServerLevel level, Entity copy) {
        return companionIdOf(copy)
                .map(level::getEntity)
                .filter(CompanionEntity.class::isInstance)
                .map(CompanionEntity.class::cast)
                .filter(companion -> companion.isAlive() && copy.getUUID().equals(companion.getAnimalCopyId()));
    }

    public static void maintain(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)
                || (companion.tickCount + companion.getId()) % CHECK_INTERVAL_TICKS != 0) {
            return;
        }
        Optional<RegisteredAnimal> wanted = wantedAnimal(companion);
        if (wanted.isEmpty()) {
            dismiss(companion);
            return;
        }
        RegisteredAnimal animal = wanted.get();
        Mob existing = liveCopy(level, companion);
        if (existing != null && fingerprintOf(existing) != animal.hashCode()) {
            dismiss(companion);
            existing = null;
        }
        if (existing == null) {
            if (level.getGameTime() >= companion.getAnimalCopyReturnsAt()) {
                spawn(level, companion, animal);
            }
        } else {
            if (!AnimalCopyRules.mayFight(companion) && existing.getTarget() != null) {
                existing.setTarget(null);
            }
            AnimalCopyRecovery.recover(existing, companion);
        }
    }

    public static void dismiss(CompanionEntity companion) {
        UUID copyId = companion.getAnimalCopyId();
        companion.setAnimalCopyId(null);
        if (copyId == null || !(companion.level() instanceof ServerLevel level)) {
            return;
        }
        Entity copy = level.getEntity(copyId);
        if (copy != null) {
            level.sendParticles(ParticleTypes.POOF, copy.getX(), copy.getY() + copy.getBbHeight() / 2.0D, copy.getZ(), 8, 0.25D, 0.25D, 0.25D, 0.02D);
            copy.discard();
        }
    }

    public static void onCopyFell(Mob copy) {
        if (!(copy.level() instanceof ServerLevel level)) {
            return;
        }
        claimingCompanion(level, copy).ifPresent(companion -> {
            companion.setAnimalCopyId(null);
            companion.setAnimalCopyReturnsAt(level.getGameTime() + RETURN_DELAY_TICKS);
            if (companion.getOwner() instanceof ServerPlayer owner) {
                owner.displayClientMessage(Component.translatable("dropzone.message.animal_copy.fell", copy.getDisplayName()), true);
            }
        });
    }

    public static boolean canStandAt(ServerLevel level, Mob mob, double x, int feetY, double z) {
        BlockPos below = new BlockPos(Mth.floor(x), feetY - 1, Mth.floor(z));
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && level.noCollision(mob, mob.getDimensions(mob.getPose()).makeBoundingBox(x, feetY, z));
    }

    public static Optional<Vec3> findStandingSpotNear(ServerLevel level, Mob mob, Entity center, double minRadius, double maxRadius) {
        RandomSource random = center.getRandom();
        for (int attempt = 0; attempt < PLACEMENT_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = minRadius + random.nextDouble() * (maxRadius - minRadius);
            double x = center.getX() + Math.cos(angle) * radius;
            double z = center.getZ() + Math.sin(angle) * radius;
            for (int dy = 1; dy >= -1; dy--) {
                int feetY = center.blockPosition().getY() + dy;
                if (canStandAt(level, mob, x, feetY, z)) {
                    return Optional.of(new Vec3(x, feetY, z));
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<RegisteredAnimal> wantedAnimal(CompanionEntity companion) {
        if (!companion.isAlive() || companion.getProfile() != CombatProfile.RANGER) {
            return Optional.empty();
        }
        return AnimalTagItem.registeredAnimal(companion.getEquippedAnimalTag());
    }

    private static Mob liveCopy(ServerLevel level, CompanionEntity companion) {
        UUID copyId = companion.getAnimalCopyId();
        if (copyId == null) {
            return null;
        }
        if (level.getEntity(copyId) instanceof Mob copy && copy.isAlive() && isCopy(copy)) {
            return copy;
        }
        companion.setAnimalCopyId(null);
        return null;
    }

    private static int fingerprintOf(Mob copy) {
        return copy.getPersistentData().getCompound(COPY_KEY).getInt(FINGERPRINT_KEY);
    }

    private static void spawn(ServerLevel level, CompanionEntity companion, RegisteredAnimal animal) {
        Optional<EntityType<?>> type = animal.entityType();
        if (type.isEmpty() || !(type.get().create(level) instanceof Mob copy)) {
            holdBack(level, companion, "its type " + animal.type() + " is not available");
            return;
        }
        try {
            copy.load(animal.data());
        } catch (RuntimeException failure) {
            Dropzone.LOGGER.warn("[dropzone] the registered {} could not be restored for a Ranger and is skipped", animal.type(), failure);
            holdBack(level, companion, "its saved data could not be loaded");
            return;
        }
        copy.setPersistenceRequired();
        copy.setAirSupply(copy.getMaxAirSupply());
        AnimalCopyOwnership.pointAt(copy, companion.getUUID());
        if (!AnimalCopyAi.install(copy, companion.getUUID())) {
            holdBack(level, companion, "it does not walk on the ground the way a wolf does");
            return;
        }
        Vec3 spot = findStandingSpotNear(level, copy, companion, 1.5D, 3.0D).orElse(companion.position());
        copy.moveTo(spot.x, spot.y, spot.z, companion.getYRot(), 0.0F);
        copy.getPersistentData().put(COPY_KEY, marker(companion, animal));

        companion.setAnimalCopyId(copy.getUUID());
        if (!level.addFreshEntity(copy)) {
            companion.setAnimalCopyId(null);
            return;
        }
        level.sendParticles(ParticleTypes.POOF, copy.getX(), copy.getY() + copy.getBbHeight() / 2.0D, copy.getZ(), 8, 0.25D, 0.25D, 0.25D, 0.02D);
    }

    private static CompoundTag marker(CompanionEntity companion, RegisteredAnimal animal) {
        CompoundTag marker = new CompoundTag();
        marker.putUUID(COMPANION_KEY, companion.getUUID());
        marker.putInt(FINGERPRINT_KEY, animal.hashCode());
        return marker;
    }

    private static void holdBack(ServerLevel level, CompanionEntity companion, String reason) {
        Dropzone.LOGGER.warn("[dropzone] a Ranger's animal copy was not spawned because {}; trying again in {} ticks", reason, RETURN_DELAY_TICKS);
        companion.setAnimalCopyReturnsAt(level.getGameTime() + RETURN_DELAY_TICKS);
    }
}
