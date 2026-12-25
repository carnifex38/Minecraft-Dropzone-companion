package com.dorosz.dropzone.homebase;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.ai.formation.FormationResolver;
import com.dorosz.dropzone.ai.formation.FormationSlot;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.GrowthService;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.network.CompanionListPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CompanionListing {
    private CompanionListing() {}

    private static final Comparator<CompanionListPayload.Entry> DISPLAY_ORDER = Comparator
            .comparing((CompanionListPayload.Entry entry) -> entry.name(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(CompanionListPayload.Entry::companionId);

    public static CompanionListPayload build(MinecraftServer server, ServerPlayer owner) {
        Map<UUID, FormationSlot> effectiveSlots = FormationResolver.currentSlots(owner);
        List<CompanionListPayload.Entry> entries = new ArrayList<>();
        for (Map.Entry<UUID, CompanionRegistry.Entry> owned : CompanionRegistry.ownedBy(server, owner.getUUID()).entrySet()) {
            CompanionRegistry.Entry location = owned.getValue();
            CompanionEntity companion = CompanionRegistry.tryGetLoaded(server, owned.getKey());
            boolean following = companion != null && FormationResolver.isFollowing(companion, owner);
            Optional<FormationSlot> manual = companion != null ? companion.getManualFormationSlot() : Optional.empty();
            Optional<FormationSlot> slot = following ? Optional.ofNullable(effectiveSlots.get(owned.getKey())) : manual;
            String dimensionId = (companion != null ? companion.level().dimension() : location.dimension()).location().toString();
            BlockPos position = companion != null ? companion.blockPosition() : location.blockPos();
            entries.add(new CompanionListPayload.Entry(owned.getKey(), location.name(), location.skinId(), location.skinUrl(),
                    dimensionId, position, following, manual.isPresent(),
                    slot.map(FormationSlot::col).orElse(0), slot.map(FormationSlot::row).orElse(0),
                    location.mode(),
                    companion != null ? companion.getHealth() : CompanionListPayload.Entry.HEALTH_UNKNOWN,
                    companion != null ? companion.getMaxHealth() : CompanionListPayload.Entry.HEALTH_UNKNOWN,
                    companion != null ? companion.summonReadyAt() : location.summonReadyAt(),
                    companion != null ? companion.isAwayRecovering() : location.awayRecovering(),
                    companion != null ? GrowthService.picksWaiting(companion, owner.getUUID()) : lastKnownPicksWaiting(location)));
        }
        entries.sort(DISPLAY_ORDER);
        return new CompanionListPayload(entries);
    }

    private static int lastKnownPicksWaiting(CompanionRegistry.Entry location) {
        return GrowthRegistry.definitions().rules().enabled() ? location.picksWaiting() : 0;
    }

    public static void send(ServerPlayer owner) {
        PacketDistributor.sendToPlayer(owner, build(owner.serverLevel().getServer(), owner));
    }
}
