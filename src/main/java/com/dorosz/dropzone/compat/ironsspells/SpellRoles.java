package com.dorosz.dropzone.compat.ironsspells;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.compat.SpellcastingIntegration.Role;
import com.dorosz.dropzone.entity.CombatProfile;

public final class SpellRoles {

    public enum Aim {
        ENEMY,
        SELF,
        ALLY,
        ALLY_AREA,
        SELF_AREA
    }

    public record Entry(Role role, Aim aim, double maxRange, float healBelow, @Nullable String effect) {}

    private static final double PROJECTILE_RANGE = 24.0D;
    private static final double LOBBED_RANGE = 20.0D;
    private static final double SHORT_RANGE = 16.0D;
    private static final double SLASH_RANGE = 7.0D;
    private static final double SELF_RANGE = 0.0D;
    private static final double ALLY_RANGE = 24.0D;
    private static final double FORTIFY_RADIUS = 8.0D;
    private static final float ANY_HEALTH = 1.0F;

    private static final Map<String, Entry> SPELLCASTER = buildSpellcaster();
    private static final Map<String, Entry> CLERIC = buildCleric();

    private SpellRoles() {}

    public static Entry forSpell(String spellId, CombatProfile profile) {
        return table(profile).get(spellId);
    }

    public static Map<String, Entry> table(CombatProfile profile) {
        return profile == CombatProfile.CLERIC ? CLERIC : SPELLCASTER;
    }

    public static Set<String> spellIds() {
        Set<String> all = new LinkedHashSet<>(SPELLCASTER.keySet());
        all.addAll(CLERIC.keySet());
        return all;
    }

    private static Map<String, Entry> buildSpellcaster() {
        Map<String, Entry> table = new LinkedHashMap<>();
        attack(table, "firebolt", PROJECTILE_RANGE);
        attack(table, "icicle", PROJECTILE_RANGE);
        attack(table, "magic_missile", PROJECTILE_RANGE);
        attack(table, "guiding_bolt", PROJECTILE_RANGE);
        attack(table, "ball_lightning", LOBBED_RANGE);
        attack(table, "blood_needles", SHORT_RANGE);
        attack(table, "blood_slash", SLASH_RANGE);
        attack(table, "lightning_lance", PROJECTILE_RANGE);
        attack(table, "magic_arrow", PROJECTILE_RANGE);
        attack(table, "poison_arrow", LOBBED_RANGE);
        attack(table, "acid_orb", LOBBED_RANGE);
        attack(table, "snowball", LOBBED_RANGE);
        heal(table, "heal", Aim.SELF, SELF_RANGE, ANY_HEALTH);
        heal(table, "greater_heal", Aim.SELF, SELF_RANGE, ANY_HEALTH);
        return table;
    }

    private static Map<String, Entry> buildCleric() {
        Map<String, Entry> table = new LinkedHashMap<>();
        heal(table, "blessing_of_life", Aim.ALLY, ALLY_RANGE, 0.75F);
        heal(table, "heal", Aim.SELF, SELF_RANGE, 0.6F);
        heal(table, "healing_circle", Aim.ALLY_AREA, ALLY_RANGE, 0.75F);
        heal(table, "greater_heal", Aim.SELF, SELF_RANGE, 0.35F);
        buff(table, "fortify", Aim.SELF_AREA, FORTIFY_RADIUS, "irons_spellbooks:fortify");
        buff(table, "haste", Aim.ALLY, ALLY_RANGE, "irons_spellbooks:hastened");
        attack(table, "guiding_bolt", PROJECTILE_RANGE);
        attack(table, "wisp", PROJECTILE_RANGE);
        attack(table, "sunbeam", PROJECTILE_RANGE);
        return table;
    }

    private static void attack(Map<String, Entry> table, String spellName, double maxRange) {
        table.put("irons_spellbooks:" + spellName, new Entry(Role.ATTACK, Aim.ENEMY, maxRange, ANY_HEALTH, null));
    }

    private static void heal(Map<String, Entry> table, String spellName, Aim aim, double maxRange, float healBelow) {
        table.put("irons_spellbooks:" + spellName, new Entry(Role.HEAL, aim, maxRange, healBelow, null));
    }

    private static void buff(Map<String, Entry> table, String spellName, Aim aim, double maxRange, String effect) {
        table.put("irons_spellbooks:" + spellName, new Entry(Role.BUFF, aim, maxRange, ANY_HEALTH, effect));
    }
}
