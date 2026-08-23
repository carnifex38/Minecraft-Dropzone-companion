package com.dorosz.dropzone.entity;

/**
 * The three toggleable Home Base duties from Peter's own Home Base &amp; Companion Management
 * spec (M1 of that system) - unlike CombatStance/CombatProfile/CompanionMode (three
 * conceptually unrelated settings, each with its own named getter/setter pair on
 * CompanionEntity), these are genuinely three instances of the same concept, so
 * CompanionEntity deliberately exposes them through one generic
 * isDutyEnabled(HomeDuty)/setDutyEnabled(HomeDuty, boolean) pair instead of three near-identical
 * named pairs - see that method's own doc comment.
 *
 * All three were inert in M1 - that milestone only captured/persisted the toggle state via the
 * new Home Base tab. DEFEND_HOME is now live as of M5 (CompanionDefendHomeGoal, ai/combat/) -
 * radius-leashed combat while the companion is in CompanionMode.HOME. CROP_FARMING/
 * ANIMAL_GATHERING remain inert until M6 per the approved breakdown.
 */
public enum HomeDuty {
    DEFEND_HOME,
    CROP_FARMING,
    ANIMAL_GATHERING
}
