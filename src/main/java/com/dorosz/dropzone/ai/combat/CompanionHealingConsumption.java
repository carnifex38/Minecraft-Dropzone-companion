package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.LingeringPotionItem;
import net.minecraft.world.item.SplashPotionItem;

public class CompanionHealingConsumption {
    private enum Phase { IDLE, THROW_WINDUP, USING_FOOD, USING_POTION }

    private static final int THROW_WINDUP_TICKS = 10;
    private static final float THROW_VELOCITY = 0.35F;

    private final CompanionEntity companion;
    private Phase phase = Phase.IDLE;
    private int hotbarSlot = -1;
    private int ticksRemaining;
    private ItemStack activeItem = ItemStack.EMPTY;

    public CompanionHealingConsumption(CompanionEntity companion) {
        this.companion = companion;
    }

    public boolean isActive() {
        return this.phase != Phase.IDLE;
    }

    public boolean tryStart() {
        if (this.isActive()) {
            return false;
        }
        int slot = this.companion.findBestHealingItemSlot();
        if (slot < 0) {
            return false;
        }

        ItemStack item = this.companion.getInventory().getItem(slot);
        this.hotbarSlot = slot;
        this.activeItem = item.copyWithCount(1);
        if (item.getItem() instanceof SplashPotionItem || item.getItem() instanceof LingeringPotionItem) {
            this.phase = Phase.THROW_WINDUP;
            this.ticksRemaining = THROW_WINDUP_TICKS;
        } else {
            FoodProperties foodProperties = item.getFoodProperties(this.companion);
            this.phase = foodProperties != null ? Phase.USING_FOOD : Phase.USING_POTION;
            this.ticksRemaining = Math.max(1, item.getUseDuration(this.companion));
        }

        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone] healing: starting on {} (hotbar slot {})", item, slot);
        }
        return true;
    }

    public boolean tick() {
        if (this.phase == Phase.IDLE) {
            return true;
        }
        this.ticksRemaining--;
        if (this.ticksRemaining > 0) {
            return false;
        }

        Phase completedPhase = this.phase;
        boolean consumed = switch (completedPhase) {
            case THROW_WINDUP -> this.throwPotion();
            case USING_FOOD -> this.eatFood();
            case USING_POTION -> this.drinkPotion();
            case IDLE -> false;
        };
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] healing: completed phase={} item={} hotbarSlot={} consumed={}",
                    completedPhase, this.activeItem, this.hotbarSlot, consumed
            );
        }
        this.reset();
        return true;
    }

    private boolean throwPotion() {
        if (!(this.companion.level() instanceof ServerLevel)) {
            return false;
        }
        ItemStack potion = this.takeActiveItem();
        if (potion.isEmpty()) {
            return false;
        }

        ThrownPotion thrownPotion = new ThrownPotion(this.companion.level(), this.companion);
        thrownPotion.setItem(potion);
        thrownPotion.shootFromRotation(this.companion, 90.0F, this.companion.getYRot(), 0.0F, THROW_VELOCITY, 1.0F);
        this.companion.level().addFreshEntity(thrownPotion);
        return true;
    }

    private boolean eatFood() {
        ItemStack food = this.takeActiveItem();
        if (food.isEmpty()) {
            return false;
        }

        ItemStack result = food.finishUsingItem(this.companion.level(), this.companion);
        boolean consumed = result.isEmpty() || !ItemStack.isSameItemSameComponents(result, this.activeItem);
        this.storeResult(result);
        if (consumed) {
            this.companion.addWellFed();
        }
        return consumed;
    }

    private boolean drinkPotion() {
        ItemStack potion = this.takeActiveItem();
        if (potion.isEmpty()) {
            return false;
        }
        if (!this.companion.drinkPotion(potion)) {
            this.storeResult(potion);
            return false;
        }
        this.storeResult(new ItemStack(Items.GLASS_BOTTLE));
        return true;
    }

    private ItemStack takeActiveItem() {
        ItemStack current = this.companion.getInventory().getItem(this.hotbarSlot);
        if (current.isEmpty() || !ItemStack.isSameItemSameComponents(current, this.activeItem)) {
            return ItemStack.EMPTY;
        }
        return this.companion.getInventory().removeItem(this.hotbarSlot, 1);
    }

    private void storeResult(ItemStack result) {
        if (result.isEmpty()) {
            return;
        }
        ItemStack remainder = this.companion.getInventory().addItem(result);
        if (!remainder.isEmpty()) {
            Containers.dropItemStack(
                    this.companion.level(), this.companion.getX(), this.companion.getY(), this.companion.getZ(), remainder
            );
        }
    }

    public void cancel() {
        this.reset();
    }

    private void reset() {
        this.phase = Phase.IDLE;
        this.hotbarSlot = -1;
        this.ticksRemaining = 0;
        this.activeItem = ItemStack.EMPTY;
    }
}
