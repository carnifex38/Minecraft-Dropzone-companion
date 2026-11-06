package com.dorosz.dropzone.compat.sophisticatedbackpacks;

import com.dorosz.dropzone.entity.CompanionBackpacks;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;

final class CompanionBackpackContext extends BackpackContext.Item {
    private static final double REACH_ALLOWANCE = 4.0D;

    private final LivingEntity wearer;

    CompanionBackpackContext(String handlerName, String identifier, LivingEntity wearer) {
        super(handlerName, identifier, 0);
        this.wearer = wearer;
    }

    @Override
    public boolean canInteractWith(Player player) {
        return this.wearer.isAlive()
                && player.canInteractWithEntity(this.wearer, REACH_ALLOWANCE)
                && !CompanionBackpacks.worn(this.wearer).isEmpty();
    }
}
