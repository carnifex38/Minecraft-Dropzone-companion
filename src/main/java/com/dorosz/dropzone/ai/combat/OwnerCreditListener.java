package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class OwnerCreditListener {
    private OwnerCreditListener() {}

    @SubscribeEvent
    static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!event.getProjectile().level().isClientSide() && event.getRayTraceResult() instanceof EntityHitResult hit) {
            OwnerCredit.creditToTheOwner(event.getProjectile(), hit.getEntity());
        }
    }
}
