package com.dorosz.dropzone.growth;

import com.dorosz.dropzone.config.ServerRules;
import com.dorosz.dropzone.config.DropzoneServerConfig;
import java.util.Optional;

import com.dorosz.dropzone.chat.DialogueCategory;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.data.GrowthRules;
import com.dorosz.dropzone.growth.state.CombatXpAward;
import com.dorosz.dropzone.growth.state.CombatXpShare;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

public final class CombatXpSharing {
    public static final String PICK_WAITING_TRIGGER = "event.growth_pick_waiting";

    private CombatXpSharing() {}

    public static int shareOrb(ServerPlayer owner, int orbValue) {
        GrowthRules rules = GrowthRegistry.definitions().rules();
        if (!rules.enabled()) {
            return 0;
        }
        int gain = ServerRules.scaledExperience(CombatXpShare.shareOf(orbValue, rules.orbShare()), DropzoneServerConfig.experienceRate());
        if (gain <= 0) {
            return 0;
        }
        AABB area = owner.getBoundingBox().inflate(rules.orbShareRadius());
        int credited = 0;
        for (CompanionEntity companion : owner.level().getEntitiesOfClass(
                CompanionEntity.class, area, candidate -> candidate.isAlive() && candidate.isTame() && candidate.isOwnedBy(owner))) {
            if (!CombatXpShare.isWithin(companion.distanceToSqr(owner), rules.orbShareRadius())) {
                continue;
            }
            CombatXpAward award = GrowthService.addCombatXp(companion, gain);
            if (award.xpGained() > 0) {
                credited++;
                announceWaitingPicks(companion, owner, award);
            }
        }
        return credited;
    }

    public static Optional<String> announceWaitingPicks(CompanionEntity companion, ServerPlayer owner, CombatXpAward award) {
        if (!award.unlockedAnyTier() || companion.isSleeping()) {
            return Optional.empty();
        }
        return companion.speakLine(owner, DialogueCategory.EVENT_BARK, PICK_WAITING_TRIGGER);
    }
}
