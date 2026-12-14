package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;

public class CompanionWeaponSelectionGoal extends Goal {
    private static final long COOLDOWN_TICKS = 20L;

    private static final double RANGED_PREFERRED_DISTANCE = 15.0D;
    private static final double RANGED_PREFERRED_DISTANCE_SQR = RANGED_PREFERRED_DISTANCE * RANGED_PREFERRED_DISTANCE;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;
    private long lastCheck;

    public CompanionWeaponSelectionGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    public boolean canUse() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastCheck < COOLDOWN_TICKS) {
            return false;
        }
        this.lastCheck = time;

        LivingEntity target = this.companion.getTarget();
        if (target == null || this.companion.leavesMainHandAlone()) {
            return false;
        }

        boolean wantsRanged = this.desiresRanged(target);
        ItemStack mainhand = this.companion.getItemBySlot(EquipmentSlot.MAINHAND);
        boolean alreadyRanged = CompanionEntity.isRangedWeapon(mainhand);
        boolean alreadyMelee = CompanionEntity.isMeleeWeapon(mainhand);

        this.companion.debugCombatLog(
                "weaponSelection: profile={} wantsRanged={} mainhand={} alreadyRanged={} alreadyMelee={}",
                this.companion.getProfile(), wantsRanged, mainhand, alreadyRanged, alreadyMelee
        );

        if (wantsRanged && !alreadyRanged) {
            boolean swapped = this.companion.trySwapToWeaponOfCategory(CompanionEntity::isRangedWeapon);
            if (!swapped) {
                this.companion.debugCombatLog("weaponSelection: wanted ranged but found no bow in hotbar to swap to");
            }
            return swapped;
        }
        if (!wantsRanged && !alreadyMelee) {
            boolean swapped = this.companion.trySwapToWeaponOfCategory(CompanionEntity::isMeleeWeapon);
            if (!swapped) {
                this.companion.debugCombatLog("weaponSelection: wanted melee but found no melee weapon in hotbar to swap to");
            }
            return swapped;
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {

        return false;
    }

    private boolean desiresRanged(LivingEntity target) {
        return switch (this.companion.getProfile()) {
            case MELEE, SPELLCASTER, CLERIC, PALADIN, MYSTIC_KNIGHT -> false;
            case RANGED, RANGER -> true;
            case ADAPTIVE -> this.desiresRangedAdaptive(target);
            case MELEE_FIRST -> !this.canReachTarget(target);
        };
    }

    private boolean desiresRangedAdaptive(LivingEntity target) {
        double distanceSqr = this.companion.distanceToSqr(target);
        boolean hasLineOfSight = this.companion.getSensing().hasLineOfSight(target);
        this.companion.debugCombatLog(
                "weaponSelection adaptive: distance={} preferredDistance={} hasLineOfSight={}",
                Math.sqrt(distanceSqr), RANGED_PREFERRED_DISTANCE, hasLineOfSight
        );
        if (distanceSqr >= RANGED_PREFERRED_DISTANCE_SQR && hasLineOfSight) {
            return true;
        }
        return !this.canReachTarget(target);
    }

    private boolean canReachTarget(LivingEntity target) {
        if (!this.threatSensor.canCheckReachabilityNow()) {
            this.companion.debugCombatLog("weaponSelection reachability: cannot check right now (airborne) -> assuming reachable");
            return true;
        }
        boolean reachable = this.threatSensor.canReachByMelee(target);
        this.companion.debugCombatLog("weaponSelection reachability: canReachByMelee -> {}", reachable);
        return reachable;
    }
}
