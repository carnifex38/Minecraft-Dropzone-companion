package com.dorosz.dropzone.homebase;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.annotation.Nullable;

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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class PendingCompanionCommandQueue {
    private PendingCompanionCommandQueue() {}

    public enum Action { SUMMON, HOME, AUTO_RECALL }

    public static final int WAIT_WINDOW_TICKS = 20 * 30;
    public static final int WAKE_REFRESH_TICKS = CompanionRegistry.WAKE_TICKET_TIMEOUT_TICKS / 2;

    private record Command(UUID companionId, UUID requesterId, Action action, long expiresAtTick, long nextWakeAtTick,
                           boolean waitingForDestination) {
        Command withNextWake(long tick) {
            return new Command(this.companionId, this.requesterId, this.action, this.expiresAtTick, tick, this.waitingForDestination);
        }

        Command waitingForDestinationFrom(long tick) {
            return new Command(this.companionId, this.requesterId, this.action, tick + WAIT_WINDOW_TICKS, tick + WAKE_REFRESH_TICKS, true);
        }
    }

    private static final List<Command> PENDING = new ArrayList<>();

    public static void enqueue(MinecraftServer server, UUID companionId, UUID requesterId, Action action) {
        PENDING.removeIf(command -> command.companionId().equals(companionId) && command.action() == action);
        boolean alreadyLoaded = CompanionRegistry.tryGetLoaded(server, companionId) != null;
        if (!alreadyLoaded) {
            CompanionRegistry.wake(server, companionId);
        }
        long currentTick = server.getTickCount();
        PENDING.add(new Command(companionId, requesterId, action, currentTick + WAIT_WINDOW_TICKS, currentTick + WAKE_REFRESH_TICKS, false));
        if (!alreadyLoaded && action == Action.SUMMON) {
            ServerPlayer requester = server.getPlayerList().getPlayer(requesterId);
            CompanionRegistry.Entry entry = CompanionRegistry.ownedBy(server, requesterId).get(companionId);
            if (requester != null && entry != null) {
                requester.displayClientMessage(Component.translatable("dropzone.message.summon_pending", entry.name()), true);
            }
        }
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone-recall] enqueued {} for companion {} (requested by {}, already loaded: {})",
                    action, companionId, requesterId, alreadyLoaded);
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
            boolean expired = currentTick >= command.expiresAtTick();
            if (companion != null && !(command.waitingForDestination() && expired)) {
                Command remaining = perform(server, command, companion, currentTick);
                if (remaining != null) {
                    stillWaiting.add(remaining);
                }
            } else if (expired) {
                notifyTimeout(server, command);
            } else if (currentTick >= command.nextWakeAtTick()) {
                CompanionRegistry.wake(server, command.companionId());
                stillWaiting.add(command.withNextWake(currentTick + WAKE_REFRESH_TICKS));
            } else {
                stillWaiting.add(command);
            }
        }
        PENDING.clear();
        PENDING.addAll(stillWaiting);
    }

    @Nullable
    private static Command perform(MinecraftServer server, Command command, CompanionEntity companion, long currentTick) {
        ServerPlayer requester = server.getPlayerList().getPlayer(command.requesterId());
        if (requester == null || !requester.getUUID().equals(companion.getOwnerUUID())) {
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone-recall] dropping {} for companion {} - requester offline or not the owner", command.action(), command.companionId());
            }
            return null;
        }
        switch (command.action()) {
            case SUMMON -> {
                if (!SummonReadiness.refuseWhileRecovering(server, requester, companion.getUUID())) {
                    performSummon(command, companion, requester, true);
                }
            }
            case AUTO_RECALL -> {
                if (companion.isAwayRecovering() || companion.getMode() != CompanionMode.FOLLOW) {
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
            case HOME -> {
                return performHome(server, command, companion, requester, currentTick);
            }
        }
        return null;
    }

    private static void performSummon(Command command, CompanionEntity companion, ServerPlayer requester, boolean explicit) {
        if (!(requester.level() instanceof ServerLevel requesterLevel)) {
            return;
        }
        boolean wasAway = companion.isAwayRecovering();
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
        if (wasAway) {
            arrived.returnFromAwayRecovery();
        }
        if (explicit) {
            arrived.setMode(CompanionMode.FOLLOW);
        }
    }

    @Nullable
    private static Command performHome(MinecraftServer server, Command command, CompanionEntity companion, ServerPlayer requester, long currentTick) {
        if (companion.isAwayRecovering()) {
            requester.displayClientMessage(DefeatMessages.awaySummonFirst(companion.getName()), false);
            return null;
        }
        Optional<BlockPos> homePos = companion.getHomePos();
        ResourceKey<Level> homeDimension = companion.getHomeDimension();
        ServerLevel homeLevel = homeDimension != null ? server.getLevel(homeDimension) : null;
        if (homePos.isEmpty() || homeLevel == null) {
            requester.displayClientMessage(Component.translatable("dropzone.message.no_home_set"), false);
            return null;
        }
        if (!homeLevel.hasChunkAt(homePos.get())) {
            return keepWaitingForTheHomeChunk(server, command, companion, homeLevel, homePos.get(), currentTick);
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
        return null;
    }

    private static Command keepWaitingForTheHomeChunk(MinecraftServer server, Command command, CompanionEntity companion,
                                                      ServerLevel homeLevel, BlockPos homePos, long currentTick) {
        if (!command.waitingForDestination()) {
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone-recall] HOME for companion {}: the home chunk at {} in {} is not loaded, waiting for it",
                        command.companionId(), homePos, homeLevel.dimension().location());
            }
            CompanionRegistry.wake(homeLevel, new ChunkPos(homePos));
            return command.waitingForDestinationFrom(currentTick);
        }
        if (currentTick < command.nextWakeAtTick()) {
            return command;
        }
        CompanionRegistry.wake(homeLevel, new ChunkPos(homePos));
        CompanionRegistry.wake(server, companion.getUUID());
        return command.withNextWake(currentTick + WAKE_REFRESH_TICKS);
    }

    private static void notifyTimeout(MinecraftServer server, Command command) {
        Dropzone.LOGGER.warn("[dropzone-recall] {} for companion {} timed out after waiting for {} (requested by {})",
                command.action(), command.companionId(),
                command.waitingForDestination() ? "the home chunk to load" : "the companion's chunk to load", command.requesterId());
        if (command.action() == Action.AUTO_RECALL) {
            return;
        }
        ServerPlayer requester = server.getPlayerList().getPlayer(command.requesterId());
        if (requester != null) {
            requester.displayClientMessage(Component.translatable(command.waitingForDestination()
                    ? "dropzone.message.home_blocked" : "dropzone.message.companion_unreachable"), false);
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
