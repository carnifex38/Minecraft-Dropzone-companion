package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;

public final class NeutralMobRules {
    private static final TagKey<EntityType<?>> CALM_UNTIL_PROVOKED =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "calm_until_provoked"));

    private NeutralMobRules() {}

    public static boolean isHostileKind(Entity entity) {
        return entity instanceof Enemy;
    }

    public static boolean isNeutralKind(Entity entity) {
        return entity instanceof NeutralMob || entity.getType().is(CALM_UNTIL_PROVOKED);
    }

    public static boolean isTargetingUs(Mob mob, CompanionEntity companion) {
        LivingEntity target = mob.getTarget();
        return target != null && (target == companion || companion.isAlliedTo(target));
    }

    public static boolean isUnprovokedNeutral(LivingEntity candidate, CompanionEntity companion) {
        return candidate instanceof Mob mob && isNeutralKind(mob) && !isTargetingUs(mob, companion);
    }

    public static boolean mayHunt(LivingEntity candidate, CompanionEntity companion) {
        return !isUnprovokedNeutral(candidate, companion);
    }
}
