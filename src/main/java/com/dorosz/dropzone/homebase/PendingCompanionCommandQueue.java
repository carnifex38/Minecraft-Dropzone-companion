package com.dorosz.dropzone.homebase;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class PendingCompanionCommandQueue {
    private PendingCompanionCommandQueue() {}

    public enum Action { SUMMON, HOME, AUTO_RECALL }

    private record Command(UUID companionId, UUID requesterId, Action action, long expiresAtTick) {}

    private static final int TIMEOUT_TICKS = CompanionRegistry.WAKE_TICKET_TIMEOUT_TICKS;
    private static final List<Command> PENDING = new ArrayList<>();

    public static void enqueue(MinecraftServer server, UUID companionId, UUID requesterId, Action action) {
        PENDING.removeIf(command -> command.companionId().equals(companionId) && command.action() == action);
        if (CompanionRegistry.tryGetLoaded(server, companionId) == null) {
            CompanionRegistry.wake(server, companionId);
        }
        PENDING.add(new Command(companionId, requesterId, action, server.getTickCount() + TIMEOUT_TICKS));
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone-recall] enqueued {} for companion {} (requested by {})", action, companionId, requesterId);
        }
    }

    public static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        long currentTick = server.getTickCount();
        List<Command> stillWaiting = new ArrayList<>();
        for (Command command : PENDING) {
            CompanionEntity companion = CompanionRegistry.tryGetLoaded(server, command.companionId());
            if (companion != null) {
                perform(server, command, companion);
            } else if (currentTick >= command.expiresAtTick()) {
                notifyTimeout(server, command);
            } else {
                stillWaiting.add(command);
            }
        }
        PENDING.clear();
        PENDING.addAll(stillWaiting);
    }

    private static void perform(MinecraftServer server, Command command, CompanionEntity companion) {
        ServerPlayer requester = server.getPlayerList().getPlayer(command.requesterId());
        if (requester == null || !requester.getUUID().equals(companion.getOwnerUUID())) {
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone-recall] dropping {} for companion {} - requester offline or not the owner", command.action(), command.companionId());
            }
            return;
        }
        switch (command.action()) {
            case SUMMON -> performSummon(command, companion, requester, true);
            case AUTO_RECALL -> {
                if (companion.getMode() != CompanionMode.FOLLOW) {
                    if (DebugSettings.isCombatDebugEnabled()) {
                        Dropzone.LOGGER.info("[dropzone-recall] skipping auto recall for companion {} - mode is {}, not Follow", command.companionId(), companion.getMode());
                    }
                } else if (companion.unableToMoveToOwner()) {
                    if (DebugSettings.isCombatDebugEnabled()) {
                        Dropzone.LOGGER.info("[dropzone-recall] skipping auto recall for companion {} - sitting, leashed, or riding", command.companionId());
                    }
                } else {
                    performSummon(command, companion, requester, false);
                }
            }
            case HOME -> performHome(server, command, companion, requester);
        }
    }

    private static void performSummon(Command command, CompanionEntity companion, ServerPlayer requester, boolean explicit) {
        if (!(requester.level() instanceof ServerLevel requesterLevel)) {
            return;
        }
        CompanionEntity arrived = CompanionDimensionTravel.travelTo(companion, requesterLevel, requester.blockPosition());
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone-recall] {} for companion {}: travel from {} to {} - result: {}",
                    command.action(), command.companionId(), companion.level().dimension().location(),
                    requesterLevel.dimension().location(), arrived != null);
        }
        if (arrived == null) {
            if (explicit) {
                requester.displayClientMessage(Component.translatable("dropzone.message.no_safe_summon_spot"), false);
            }
            return;
        }
        if (explicit) {
            arrived.setMode(CompanionMode.FOLLOW);
        }
    }

    private static void performHome(MinecraftServer server, Command command, CompanionEntity companion, ServerPlayer requester) {
        Optional<BlockPos> homePos = companion.getHomePos();
        ResourceKey<Level> homeDimension = companion.getHomeDimension();
        ServerLevel homeLevel = homeDimension != null ? server.getLevel(homeDimension) : null;
        if (homePos.isEmpty() || homeLevel == null) {
            requester.displayClientMessage(Component.translatable("dropzone.message.no_home_set"), false);
            return;
        }
        CompanionEntity arrived = CompanionDimensionTravel.travelTo(companion, homeLevel, homePos.get());
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone-recall] HOME for companion {}: travel from {} to {} - result: {}",
                    command.companionId(), companion.level().dimension().location(), homeLevel.dimension().location(), arrived != null);
        }
        if (arrived != null) {
            arrived.setMode(CompanionMode.HOME);
        } else {
            requester.displayClientMessage(Component.translatable("dropzone.message.home_blocked"), false);
        }
    }

    private static void notifyTimeout(MinecraftServer server, Command command) {
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone-recall] {} for companion {} timed out - never became loaded within {} ticks",
                    command.action(), command.companionId(), TIMEOUT_TICKS);
        }
        if (command.action() == Action.AUTO_RECALL) {
            return;
        }
        ServerPlayer requester = server.getPlayerList().getPlayer(command.requesterId());
        if (requester != null) {
            requester.displayClientMessage(Component.translatable("dropzone.message.companion_unreachable"), false);
        }
    }

    public static void clear() {
        PENDING.clear();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        tick(event.getServer());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        clear();
    }
}
