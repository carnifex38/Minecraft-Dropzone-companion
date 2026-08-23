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
 * All three are inert in M1 - this milestone only captures/persists the toggle state via the new
 * Home Base tab. The actual behaviors (radius-leashed combat, crop harvesting, animal gathering)
 * are later milestones (M5/M6 per the approved breakdown) that will read these same toggles.
 */
public enum HomeDuty {
    DEFEND_HOME,
    CROP_FARMING,
    ANIMAL_GATHERING
}
