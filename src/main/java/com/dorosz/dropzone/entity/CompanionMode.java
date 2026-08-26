package com.dorosz.dropzone.entity;

/**
 * The companion's current high-level behavior. Player-selectable values are chosen through
 * client.gui.CompanionScreen and applied by CompanionEntity.setMode(); HOME is entered by
 * dismissal or death recovery instead. Keeping the value as a small enum lets the selection UI
 * change without altering how modes are stored, synced, persisted, or read by goals.
 *
 * GUARD is not implemented (it would need a guard-post position and a separately gated goal).
 * HOME plus the Defend Home duty provides radius-bound base defense but is not a generic guard
 * post selected away from home.
 *
 * HOME is different from GUARD: it IS fully wired today, just not player-selectable yet.
 * CompanionDismissalGoal (M2) switches a companion into HOME the instant it arrives home after
 * "Return to Home," replacing the earlier design where dismissal silently left CompanionMode
 * untouched (e.g. still reading FOLLOW) and suppressed re-following via a separate hidden
 * stationedAtHome flag. That split was real, live-tested Peter feedback: the Behavior tab kept
 * showing "Follow (current)" for a companion that was deliberately not following, an honest-UI
 * regression this mod otherwise takes care to avoid (see every other mode/stance/profile button's
 * own "(current)" precedent). CompanionFollowGoal/CompanionWanderGoal's existing `mode == X`
 * gates already keep Follow/Wander off while in HOME with no extra flag needed - see
 * CompanionFollowGoal's own class doc. Unlike STAY, setMode() deliberately does NOT
 * setOrderedToSit(true) for HOME - vanilla's SitWhenOrderedToGoal claims MOVE at a higher real
 * priority than every combat goal in this mod, so a "sitting" companion literally cannot defend
 * itself; a companion living independently at its base still needs to be able to fight back.
 * HOME is deliberately not exposed as a 4th Behavior-tab button: it is a lifecycle state whose
 * useful behavior depends on an assigned home, not a general movement order. CompanionScreen
 * instead labels the Mode header honestly ("Home - stationed at base") when this is live.
 */
public enum CompanionMode {
    FOLLOW,
    STAY,
    WANDER,
    HOME
}
