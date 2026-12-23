package com.dorosz.dropzone.ai.combat;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

public final class OwnerCredit {
    public static final String CREDITED_PROJECTILE_TAG = "dropzone.credited_to_owner";

    private OwnerCredit() {}

    public static boolean countsOnlyAPlayersBlows(@Nullable Entity struck) {
        return BodyParts.creatureBehind(struck).filter(creature -> creature instanceof EnderDragon).isPresent();
    }

    public static DamageSource meleeSource(CompanionEntity companion, Entity struck) {
        DamageSource inItsOwnName = companion.damageSources().mobAttack(companion);
        if (countsOnlyAPlayersBlows(struck) && companion.getOwner() instanceof Player owner) {
            return new DamageSource(inItsOwnName.typeHolder(), companion, owner);
        }
        return inItsOwnName;
    }

    public static boolean creditToTheOwner(Projectile projectile, @Nullable Entity struck) {
        if (!countsOnlyAPlayersBlows(struck)
                || !(projectile.getOwner() instanceof CompanionEntity companion)
                || !(companion.getOwner() instanceof Player owner)) {
            return false;
        }
        projectile.setOwner(owner);
        projectile.addTag(CREDITED_PROJECTILE_TAG);
        return true;
    }

    public static boolean wasStruckByACompanion(@Nullable Entity directEntity) {
        return directEntity instanceof CompanionEntity
                || (directEntity != null && directEntity.getTags().contains(CREDITED_PROJECTILE_TAG));
    }
}
