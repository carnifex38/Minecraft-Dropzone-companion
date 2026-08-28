package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.LingeringPotionItem;
import net.minecraft.world.item.SplashPotionItem;

public class CompanionHealingConsumption {
    private enum Phase { IDLE, THROW_WINDUP, USING_FOOD, USING_POTION }

    private static final int THROW_WINDUP_TICKS = 10;

    private static final float THROW_VELOCITY = 0.35F;

    private final CompanionEntity companion;
    private Phase phase = Phase.IDLE;
    private int hotbarSlot = -1;
    private ItemStack displacedHandItem = ItemStack.EMPTY;
    private int windupTicksRemaining;

    private ItemStack activeItem = ItemStack.EMPTY;

    private int potionTicksElapsed;
    private int potionDuration;

    public CompanionHealingConsumption(CompanionEntity companion) {
        this.companion = companion;
    }

    public boolean isActive() {
        return this.phase != Phase.IDLE;
    }

    public boolean tryStart() {
        int slot = this.companion.findBestHealingItemSlot();
        if (slot < 0) {
            return false;
        }
        ItemStack item = this.companion.getInventory().getItem(slot);
        this.hotbarSlot = slot;
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone] healing: starting on {} (hotbar slot {})", item, slot);
        }

        if (item.getItem() instanceof SplashPotionItem || item.getItem() instanceof LingeringPotionItem) {
            this.displacedHandItem = this.companion.getItemBySlot(EquipmentSlot.MAINHAND);
            this.companion.getInventory().setItem(slot, ItemStack.EMPTY);
            this.companion.setItemSlot(EquipmentSlot.MAINHAND, item);
            this.windupTicksRemaining = THROW_WINDUP_TICKS;
            this.phase = Phase.THROW_WINDUP;
        } else {

            FoodProperties foodProperties = item.getFoodProperties(this.companion);
            boolean isFood = foodProperties != null;
            this.displacedHandItem = this.companion.getItemBySlot(EquipmentSlot.OFFHAND);
            this.companion.getInventory().setItem(slot, ItemStack.EMPTY);
            this.companion.setItemSlot(EquipmentSlot.OFFHAND, item);
            this.companion.startUsingItem(InteractionHand.OFF_HAND);
            if (isFood) {
                this.phase = Phase.USING_FOOD;
            } else {
                this.activeItem = item;
                this.potionDuration = item.getUseDuration(this.companion);
                this.potionTicksElapsed = 0;
                this.phase = Phase.USING_POTION;
            }
        }
        return true;
    }

    public boolean tick() {
        switch (this.phase) {
            case THROW_WINDUP -> {
                this.windupTicksRemaining--;
                if (this.windupTicksRemaining <= 0) {
                    this.throwPotion();
                    this.finishAndRestoreHand(EquipmentSlot.MAINHAND);
                }
            }
            case USING_FOOD -> {

                if (!this.companion.isUsingItem()) {

                    this.companion.addWellFed();
                    if (DebugSettings.isCombatDebugEnabled()) {
                        Dropzone.LOGGER.info(
                                "[dropzone] healing: finished eating (hotbar slot {}, offhand now {})",
                                this.hotbarSlot, this.companion.getItemBySlot(EquipmentSlot.OFFHAND)
                        );
                    }
                    this.finishAndRestoreHand(EquipmentSlot.OFFHAND);
                }
            }
            case USING_POTION -> {

                this.potionTicksElapsed++;
                if (this.potionTicksElapsed >= this.potionDuration - 1) {
                    ItemStack beforeConsume = this.activeItem.copy();
                    if (this.companion.isUsingItem()) {
                        this.companion.stopUsingItem();
                    }
                    boolean drank = this.companion.drinkPotion(this.activeItem);
                    if (DebugSettings.isCombatDebugEnabled()) {
                        Dropzone.LOGGER.info(
                                "[dropzone] healing: drank {} -> {} (drank={}, hotbar slot {}, potionTicksElapsed={}/{})",
                                beforeConsume, this.activeItem, drank, this.hotbarSlot, this.potionTicksElapsed, this.potionDuration
                        );
                    }
                    this.activeItem = ItemStack.EMPTY;
                    this.finishAndRestoreHand(EquipmentSlot.OFFHAND);
                }
            }
            case IDLE -> {
            }
        }
        return this.phase == Phase.IDLE;
    }

    private void throwPotion() {
        ItemStack potionStack = this.companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (this.companion.level() instanceof ServerLevel) {
            ThrownPotion thrownPotion = new ThrownPotion(this.companion.level(), this.companion);
            thrownPotion.setItem(potionStack);

            thrownPotion.shootFromRotation(this.companion, 90.0F, this.companion.getYRot(), 0.0F, THROW_VELOCITY, 1.0F);
            this.companion.level().addFreshEntity(thrownPotion);

            potionStack.consume(1, this.companion);
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] healing: threw {} (from hotbar slot {})", potionStack, this.hotbarSlot);
            }
        }
    }

    private void finishAndRestoreHand(EquipmentSlot hand) {
        ItemStack remaining = this.companion.getItemBySlot(hand);
        if (!remaining.isEmpty()) {
            this.companion.getInventory().setItem(this.hotbarSlot, remaining);
        }
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] healing: restoring {} - stack after use was {} (hotbar slot {} gets {})",
                    hand, remaining, this.hotbarSlot, remaining.isEmpty() ? "nothing back" : remaining
            );
        }
        this.companion.setItemSlot(hand, this.displacedHandItem);
        this.displacedHandItem = ItemStack.EMPTY;
        this.phase = Phase.IDLE;
    }

    public void cancel() {
        if (this.phase == Phase.IDLE) {
            return;
        }
        if (this.companion.isUsingItem()) {
            this.companion.stopUsingItem();
        }
        EquipmentSlot hand = this.phase == Phase.THROW_WINDUP ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
        this.finishAndRestoreHand(hand);
    }
}
