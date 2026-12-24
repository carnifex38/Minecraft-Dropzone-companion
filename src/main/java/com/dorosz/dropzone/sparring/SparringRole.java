package com.dorosz.dropzone.sparring;

import javax.annotation.Nullable;

public record SparringRole(Object board, int side, boolean fighting) {
    public enum AttackerKind {
        NOTHING_ALIVE,
        HOSTILE_CREATURE,
        ANYONE_ELSE
    }

    public enum Blow {
        ORDINARY,
        KEPT_ABOVE_YIELDING,
        REFUSED
    }

    public static boolean isFighting(@Nullable SparringRole role) {
        return role != null && role.fighting;
    }

    public static boolean areOpponents(@Nullable SparringRole first, @Nullable SparringRole second) {
        return isFighting(first) && isFighting(second) && first.board.equals(second.board) && first.side != second.side;
    }

    public static boolean mayShelter(@Nullable SparringRole helper, @Nullable SparringRole sheltered) {
        if (!isFighting(sheltered)) {
            return true;
        }
        return isFighting(helper) && helper.board.equals(sheltered.board) && helper.side == sheltered.side;
    }

    public static boolean mayTarget(@Nullable SparringRole attacker, @Nullable SparringRole target) {
        if (isFighting(attacker) || isFighting(target)) {
            return areOpponents(attacker, target);
        }
        return true;
    }

    public static Blow judge(@Nullable SparringRole attacker, @Nullable SparringRole victim, AttackerKind attackerKind) {
        if (isFighting(attacker)) {
            return areOpponents(attacker, victim) ? Blow.KEPT_ABOVE_YIELDING : Blow.REFUSED;
        }
        if (!isFighting(victim)) {
            return Blow.ORDINARY;
        }
        return attackerKind == AttackerKind.ANYONE_ELSE ? Blow.REFUSED : Blow.KEPT_ABOVE_YIELDING;
    }

    public static float damageKeepingAboveYielding(float damage, float health, float absorption) {
        float mostAllowed = Math.max(0.0F, health - SparringRules.YIELD_HEALTH) + absorption;
        return Math.min(damage, mostAllowed);
    }
}
