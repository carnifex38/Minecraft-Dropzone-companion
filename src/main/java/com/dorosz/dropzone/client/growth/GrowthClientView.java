package com.dorosz.dropzone.client.growth;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.network.GrowthDefinitionsPayload;
import com.dorosz.dropzone.growth.network.GrowthDefinitionsSink;
import com.dorosz.dropzone.growth.network.GrowthStatePayload;
import com.dorosz.dropzone.growth.network.GrowthStateSink;
import com.dorosz.dropzone.growth.state.CombatProgress;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.growth.view.BondProgress;
import com.dorosz.dropzone.growth.view.GrowthTreeView;
import com.dorosz.dropzone.social.RelationshipTier;

public final class GrowthClientView {
    private GrowthClientView() {}

    public record Snapshot(
            GrowthTreeView tree,
            CombatProgress combat,
            BondProgress bond,
            Set<GrowthLane> activeLanes,
            Map<String, GrowthDefinitionsPayload.PerkEntry> perks
    ) {
        public Snapshot {
            activeLanes = Set.copyOf(activeLanes);
            perks = Map.copyOf(perks);
        }

        public Optional<GrowthDefinitionsPayload.PerkEntry> perk(String perkId) {
            return Optional.ofNullable(this.perks.get(perkId));
        }
    }

    public static boolean tabAvailable() {
        return GrowthDefinitionsSink.get().filter(definitions -> definitions.enabled() && !definitions.trees().isEmpty()).isPresent();
    }

    public static Optional<Snapshot> snapshot(CompanionEntity companion) {
        Optional<GrowthDefinitionsPayload> definitions = GrowthDefinitionsSink.get();
        Optional<GrowthStatePayload> state = GrowthStateSink.get(companion.getId());
        if (definitions.isEmpty() || state.isEmpty() || !definitions.get().enabled()) {
            return Optional.empty();
        }
        Optional<TreeDefinition> tree = definitions.get().trees().stream()
                .filter(candidate -> candidate.id().equals(state.get().treeId()))
                .findFirst();
        if (tree.isEmpty()) {
            return Optional.empty();
        }

        Map<String, GrowthDefinitionsPayload.PerkEntry> perks = new HashMap<>();
        for (GrowthDefinitionsPayload.PerkEntry perk : definitions.get().perks()) {
            perks.put(perk.id(), perk);
        }
        CompanionGrowth growth = new CompanionGrowth();
        growth.setCombatXp(state.get().combatXp());
        for (GrowthStatePayload.Pick pick : state.get().picks()) {
            growth.recordPick(pick.trackId(), pick.tierIndex(), pick.perkId());
        }
        CombatProgress combat = CombatProgress.of(state.get().combatXp(), definitions.get().maxLevel());
        BondProgress bond = BondProgress.of(state.get().bondPoints());
        Set<GrowthLane> lanes = GrowthLane.activeFor(companion.getProfile());
        GrowthPicks.Standing standing = new GrowthPicks.Standing(combat.level(), RelationshipTier.fromPoints(state.get().bondPoints()), lanes);
        GrowthTreeView view = GrowthTreeView.build(
                true,
                tree.get(),
                growth,
                standing,
                perkId -> Optional.ofNullable(perks.get(perkId)).map(GrowthDefinitionsPayload.PerkEntry::available).orElse(false)
        );
        return Optional.of(new Snapshot(view, combat, bond, lanes, perks));
    }

    public static int picksWaiting(Optional<Snapshot> snapshot) {
        return snapshot.map(value -> value.tree().picksWaiting()).orElse(0);
    }
}
