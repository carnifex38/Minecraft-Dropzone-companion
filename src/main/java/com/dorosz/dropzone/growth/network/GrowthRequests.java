package com.dorosz.dropzone.growth.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.GrowthCeremony;
import com.dorosz.dropzone.growth.GrowthOffers;
import com.dorosz.dropzone.growth.GrowthService;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.GrowthPicks;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class GrowthRequests {
    public enum Status {
        OK,
        NO_SUCH_COMPANION,
        NOT_OWNER,
        MISSING_ITEM,
        REFUSED
    }

    public record Outcome(Status status, Optional<GrowthPicks.Result> pick) {
        public static Outcome of(Status status) {
            return new Outcome(status, Optional.empty());
        }

        public boolean accepted() {
            return this.status == Status.OK;
        }
    }

    private GrowthRequests() {}

    private static Optional<CompanionEntity> ownedCompanion(ServerPlayer player, int entityId, Outcome[] failure) {
        if (!(player.level().getEntity(entityId) instanceof CompanionEntity companion)) {
            failure[0] = Outcome.of(Status.NO_SUCH_COMPANION);
            return Optional.empty();
        }
        if (!companion.isOwnedBy(player)) {
            failure[0] = Outcome.of(Status.NOT_OWNER);
            return Optional.empty();
        }
        return Optional.of(companion);
    }

    public static Outcome choose(ServerPlayer player, ChooseGrowthPerkPayload payload) {
        Outcome[] failure = new Outcome[1];
        Optional<CompanionEntity> found = ownedCompanion(player, payload.entityId(), failure);
        if (found.isEmpty()) {
            return failure[0];
        }
        CompanionEntity companion = found.get();
        GrowthPicks.Request request = payload.request();
        GrowthPicks.Result checked = GrowthService.check(companion, player.getUUID(), request);
        if (checked != GrowthPicks.Result.OK) {
            return new Outcome(Status.REFUSED, Optional.of(checked));
        }
        Optional<TreeDefinition.Offer> offer = GrowthService.optionAt(companion, request).flatMap(TreeDefinition.Option::offer);
        if (offer.isPresent()) {
            return offerKeepsake(player, companion, request, offer.get());
        }
        GrowthPicks.Result picked = GrowthService.pick(companion, player.getUUID(), request);
        return new Outcome(picked == GrowthPicks.Result.OK ? Status.OK : Status.REFUSED, Optional.of(picked));
    }

    private static Outcome offerKeepsake(ServerPlayer player, CompanionEntity companion, GrowthPicks.Request request, TreeDefinition.Offer offer) {
        OptionalInt slot = GrowthOffers.slotOf(player.getInventory(), offer.itemTag());
        if (slot.isEmpty()) {
            player.displayClientMessage(Component.translatable("dropzone.growth.offer_missing"), true);
            return Outcome.of(Status.MISSING_ITEM);
        }
        GrowthService.dropKeepsake(companion);
        GrowthPicks.Result picked = GrowthService.pick(companion, player.getUUID(), request);
        if (picked != GrowthPicks.Result.OK) {
            return new Outcome(Status.REFUSED, Optional.of(picked));
        }
        ItemStack offered = player.getInventory().removeItem(slot.getAsInt(), 1);
        companion.keepsake().keep(offered, request.trackId(), request.tierIndex());
        String perkId = companion.growth().pickAt(request.trackId(), request.tierIndex()).orElse("");
        GrowthCeremony.perform(player, companion, perkId);
        return new Outcome(Status.OK, Optional.of(picked));
    }

    public static Outcome reset(ServerPlayer player, ResetGrowthPayload payload) {
        Outcome[] failure = new Outcome[1];
        Optional<CompanionEntity> found = ownedCompanion(player, payload.entityId(), failure);
        if (found.isEmpty()) {
            return failure[0];
        }
        GrowthService.resetPicks(found.get());
        return Outcome.of(Status.OK);
    }

    public static boolean sendState(ServerPlayer player, int entityId) {
        Outcome[] failure = new Outcome[1];
        Optional<CompanionEntity> found = ownedCompanion(player, entityId, failure);
        if (found.isEmpty()) {
            return false;
        }
        PacketDistributor.sendToPlayer(player, stateOf(found.get(), player.getUUID()));
        return true;
    }

    private static String keepsakeItem(CompanionEntity companion) {
        return companion.keepsake().isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(companion.keepsake().stack().getItem()).toString();
    }

    public static GrowthStatePayload stateOf(CompanionEntity companion, UUID ownerId) {
        List<GrowthStatePayload.Pick> picks = new ArrayList<>();
        for (Map.Entry<String, Map<Integer, String>> track : companion.growth().picksView().entrySet()) {
            for (Map.Entry<Integer, String> pick : track.getValue().entrySet()) {
                if (picks.size() < GrowthStatePayload.MAX_PICKS) {
                    picks.add(new GrowthStatePayload.Pick(track.getKey(), pick.getKey(), pick.getValue()));
                }
            }
        }
        String treeId = GrowthService.treeFor(companion.growth(), GrowthRegistry.definitions()).map(TreeDefinition::id).orElse("");
        return new GrowthStatePayload(
                companion.getId(),
                companion.growth().combatXp(),
                companion.getRelationship(ownerId).points(),
                treeId,
                picks,
                keepsakeItem(companion)
        );
    }
}
