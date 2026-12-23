package com.dorosz.dropzone.ai.combat;

import java.util.Optional;

import javax.annotation.Nullable;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

public final class BodyParts {
    private BodyParts() {}

    public static Optional<LivingEntity> creatureBehind(@Nullable Entity entity) {
        if (entity instanceof LivingEntity creature) {
            return Optional.of(creature);
        }
        if (entity instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity creature) {
            return Optional.of(creature);
        }
        return Optional.empty();
    }

    public static boolean isMadeOfParts(LivingEntity creature) {
        PartEntity<?>[] parts = creature.getParts();
        return creature.isMultipartEntity() && parts != null && parts.length > 0;
    }

    public static Vec3 nearestPointOf(Entity bodyPart, Vec3 from) {
        AABB box = bodyPart.getBoundingBox();
        return new Vec3(
                Mth.clamp(from.x, box.minX, box.maxX),
                Mth.clamp(from.y, box.minY, box.maxY),
                Mth.clamp(from.z, box.minZ, box.maxZ));
    }

    public static Optional<Entity> nearestWithin(LivingEntity creature, Vec3 from, double reach) {
        if (!isMadeOfParts(creature)) {
            return Optional.empty();
        }
        Entity nearest = null;
        double nearestSqr = reach * reach;
        for (PartEntity<?> part : creature.getParts()) {
            double distanceSqr = part.getBoundingBox().distanceToSqr(from);
            if (distanceSqr <= nearestSqr) {
                nearestSqr = distanceSqr;
                nearest = part;
            }
        }
        return Optional.ofNullable(nearest);
    }
}
