package com.dorosz.dropzone.entity;

/**
 * The companion's current high-level behavior. Selected via the interaction dialogue
 * (see client.gui.CompanionScreen) - deliberately just an enum + a switch in
 * CompanionEntity.applyMode() so it's trivial to relocate the *selection UI* later (a proper
 * conversation system, a radial menu, whatever) without touching how modes are stored, synced,
 * or how goals read them.
 *
 * GUARD is not implemented yet (needs a guard-post position + a goal to hold it) - add it here
 * and wire a corresponding case in applyMode()/a new goal when that's built; nothing else in
 * this enum's callers needs to change shape to support it.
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
 * Not yet exposed as a 4th Behavior-tab button - selecting it manually, away from home, wouldn't
 * do anything M4 (Idle Base Life) doesn't yet give it real content for; CompanionScreen instead
 * just labels the Mode header honestly ("Home - stationed at base") when this is the live mode,
 * the same "surface real state, don't add a premature control" call already made for GUARD.
 */
public enum CompanionMode {
    FOLLOW,
    STAY,
    WANDER,
    HOME
}
