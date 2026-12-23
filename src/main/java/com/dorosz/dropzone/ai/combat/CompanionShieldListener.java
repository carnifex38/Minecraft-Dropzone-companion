package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class CompanionShieldListener {

    public static final float LATE_GUARD_DAMAGE_FRACTION = 0.5F;

    private CompanionShieldListener() {}

    @SubscribeEvent
    static void onShieldBlock(LivingShieldBlockEvent event) {
        if (!(event.getEntity() instanceof CompanionEntity companion) || !event.getBlocked() || !CompanionCombat.integration().guardsWithShield()) {
            return;
        }
        LivingEntity attacker = event.getDamageSource().getEntity() instanceof LivingEntity living ? living : null;
        if (companion.isInParryWindow()) {
            companion.onParried(attacker, event.getOriginalBlockedDamage());
            return;
        }
        float guardedDamage = event.getOriginalBlockedDamage() * LATE_GUARD_DAMAGE_FRACTION;
        event.setBlockedDamage(guardedDamage);
        companion.debugCombatLog(
                "shield guard: late block of {} from {} absorbs {} ({} ticks after raising)",
                event.getOriginalBlockedDamage(), attacker, guardedDamage, companion.ticksSinceShieldRaised()
        );
    }
}
