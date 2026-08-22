package com.dorosz.dropzone.entity;

/**
 * The companion's weapon-tactics profile - orthogonal to CombatStance (that decides
 * whether/who to fight; this decides HOW, weapon-category-wise, once a target exists). Selected
 * via the same Behavior tab as mode and stance (see client.gui.CompanionScreen).
 *
 * See ai.combat.CompanionWeaponSelectionGoal for where the actual category-switching decision
 * lives, and CompanionEntity.trySwapToWeaponOfCategory() for the mechanics of actually swapping
 * the hotbar item into MAINHAND. MELEE is the default for both new and existing (pre-patch)
 * companions - it's exactly today's always-melee behavior, so nobody's saved companion changes
 * behavior on load just because this feature shipped.
 */
public enum CombatProfile {
    /** Always melee. Never equips or fires a ranged weapon under any circumstance. */
    MELEE,
    /** Always ranged. Kites (backs away while maintaining line of sight) if the target closes
     *  in - see CompanionRangedAttackGoal (a thin gate over vanilla's own RangedBowAttackGoal,
     *  which already implements this kiting behavior). Never melees. */
    RANGED,
    /** Switches live based on distance and line of sight: far + visible -> ranged, close ->
     *  melee, and (the one reachability-driven rule) if it would otherwise default to melee but
     *  can't actually path to the target, switches to ranged instead of getting stuck. */
    ADAPTIVE,
    /** Melee by default regardless of distance/visibility - switches to ranged only when the
     *  target becomes genuinely unreachable by path (not a distance/LOS decision at all, unlike
     *  ADAPTIVE), and switches immediately back to melee the moment it becomes reachable again. */
    MELEE_FIRST
}
