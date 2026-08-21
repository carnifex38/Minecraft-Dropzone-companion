package com.dorosz.dropzone.entity;

/**
 * The companion's current high-level behavior. Selected via the interaction dialogue
 * (see client.gui.CompanionModeScreen) - deliberately just an enum + a switch in
 * CompanionEntity.applyMode() so it's trivial to relocate the *selection UI* later (a proper
 * conversation system, a radial menu, whatever) without touching how modes are stored, synced,
 * or how goals read them.
 *
 * GUARD is not implemented yet (needs a guard-post position + a goal to hold it) - add it here
 * and wire a corresponding case in applyMode()/a new goal when that's built; nothing else in
 * this enum's callers needs to change shape to support it.
 */
public enum CompanionMode {
    FOLLOW,
    STAY,
    WANDER
}
