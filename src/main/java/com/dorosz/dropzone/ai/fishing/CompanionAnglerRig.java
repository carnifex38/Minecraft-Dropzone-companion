package com.dorosz.dropzone.ai.fishing;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionFishingHookClearPayload;
import com.dorosz.dropzone.network.CompanionFishingHookPayload;
import com.mojang.authlib.GameProfile;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class CompanionAnglerRig {
    private CompanionAnglerRig() {}

    public enum CastState {
        NO_ROD,
        CASTING,
        WAITING,
        CAUGHT
    }

    private static final double MAX_HORIZONTAL_DRIFT = 1.0D;
    private static final double MAX_HORIZONTAL_DRIFT_SQR = MAX_HORIZONTAL_DRIFT * MAX_HORIZONTAL_DRIFT;

    private static CompanionEntity catchTarget;
    private static Consumer<List<ItemStack>> catchHandler;
    private static final Map<UUID, GameProfile> ANGLER_PROFILES = new ConcurrentHashMap<>();
    private static final Field NIBBLE_FIELD = resolveNibbleField();

    private static Field resolveNibbleField() {
        try {
            Field field = FishingHook.class.getDeclaredField("nibble");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException e) {
            Dropzone.LOGGER.error("[dropzone-fishing] could not access FishingHook#nibble; no fishing job will ever detect a bite", e);
            return null;
        }
    }

    public static boolean isRodEquipped(CompanionEntity companion) {
        return companion.trySwapToToolType(FishingRodItem.class);
    }

    public static CastState tick(CompanionEntity companion, BlockPos spot, Consumer<List<ItemStack>> onCatch) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return CastState.NO_ROD;
        }
        if (!isRodEquipped(companion)) {
            return CastState.NO_ROD;
        }

        FakePlayer angler = resolveAngler(companion, level);
        angler.setPos(companion.getX(), companion.getY(), companion.getZ());

        if (angler.fishing != null && angler.fishing.isRemoved()) {
            angler.fishing = null;
        } else if (angler.fishing != null) {
            recenterIfDrifting(level, angler.fishing, spot);
        }

        CastState result;
        if (angler.fishing == null) {
            angler.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(spot));
            castOrReel(companion, level, angler);
            result = CastState.CASTING;
        } else if (!isBiting(angler.fishing)) {
            result = CastState.WAITING;
        } else {
            catchTarget = companion;
            catchHandler = onCatch;
            try {
                castOrReel(companion, level, angler);
            } finally {
                catchTarget = null;
                catchHandler = null;
            }
            result = CastState.CAUGHT;
        }

        if (angler.fishing != null && !angler.fishing.isRemoved()) {
            broadcastHookPosition(companion, angler.fishing);
        } else {
            broadcastHookCleared(companion);
        }
        return result;
    }

    public static void stop(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return;
        }
        FakePlayer angler = resolveAngler(companion, level);
        if (angler.fishing != null) {
            angler.fishing.discard();
            broadcastHookCleared(companion);
        }
    }

    public static void forget(CompanionEntity companion) {
        ANGLER_PROFILES.remove(companion.getUUID());
    }

    private static void broadcastHookPosition(CompanionEntity companion, FishingHook hook) {
        PacketDistributor.sendToPlayersTrackingEntity(
                companion, new CompanionFishingHookPayload(companion.getId(), hook.getX(), hook.getY(), hook.getZ())
        );
    }

    private static void broadcastHookCleared(CompanionEntity companion) {
        PacketDistributor.sendToPlayersTrackingEntity(companion, new CompanionFishingHookClearPayload(companion.getId()));
    }

    private static void castOrReel(CompanionEntity companion, ServerLevel level, FakePlayer angler) {
        ItemStack rod = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        angler.setItemInHand(InteractionHand.MAIN_HAND, rod);
        InteractionResultHolder<ItemStack> result = rod.getItem().use(level, angler, InteractionHand.MAIN_HAND);
        companion.setItemSlot(EquipmentSlot.MAINHAND, result.getObject());
    }

    private static void recenterIfDrifting(ServerLevel level, FishingHook hook, BlockPos spot) {
        if (!level.getFluidState(hook.blockPosition()).is(FluidTags.WATER)) {
            return;
        }
        double dx = hook.getX() - (spot.getX() + 0.5D);
        double dz = hook.getZ() - (spot.getZ() + 0.5D);
        if (dx * dx + dz * dz > MAX_HORIZONTAL_DRIFT_SQR) {
            hook.setPos(spot.getX() + 0.5D, hook.getY(), spot.getZ() + 0.5D);
        }
    }

    private static boolean isBiting(FishingHook hook) {
        if (NIBBLE_FIELD == null) {
            return false;
        }
        try {
            return NIBBLE_FIELD.getInt(hook) > 0;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static FakePlayer resolveAngler(CompanionEntity companion, ServerLevel level) {
        GameProfile profile = ANGLER_PROFILES.computeIfAbsent(companion.getUUID(), id -> {
            UUID anglerId = UUID.nameUUIDFromBytes(("dropzone-angler-" + id).getBytes());
            return new GameProfile(anglerId, "[dropzone-angler]");
        });
        return FakePlayerFactory.get(level, profile);
    }

    @SubscribeEvent
    static void onItemFished(ItemFishedEvent event) {
        Consumer<List<ItemStack>> handler = catchHandler;
        if (catchTarget == null || handler == null) {
            return;
        }
        handler.accept(event.getDrops());
        event.setCanceled(true);
    }
}
