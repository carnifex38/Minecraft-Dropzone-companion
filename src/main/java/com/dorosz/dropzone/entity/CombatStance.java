package com.dorosz.dropzone.entity;

/**
 * The companion's combat temperament - orthogonal to CompanionMode (FOLLOW/STAY/WANDER covers
 * movement; this covers "will it fight, and how eagerly"). Selected via the same interaction
 * dialogue as mode (see client.gui.CompanionScreen).
 *
 * Each stance is a strict superset of the previous one's willingness to fight - see the
 * ai.combat goal wrapper classes (CompanionDefendOwnerGoal, CompanionAssistOwnerGoal,
 * CompanionSelfDefenseGoal, CompanionHuntHostilesGoal), each gated on one of these tiers, for
 * where the actual behavior lives. This enum only names the tiers.
 */
public enum CombatStance {
    /** Never fights via AI, even if attacked directly - no target-selector goal ever engages. */
    PASSIVE,
    /** Fights back if hit, and defends the owner if the owner is hit - won't join a fight the
     *  owner started on its own. */
    DEFENSIVE,
    /** DEFENSIVE, plus also assists whatever the owner is currently attacking - the full
     *  vanilla-tamed-wolf-equivalent temperament, and the default for a newly tamed companion. */
    REACTIVE,
    /** REACTIVE, plus proactively hunts nearby hostile mobs on its own within a dedicated
     *  search radius, even before anyone's been hit. */
    AGGRESSIVE
}
