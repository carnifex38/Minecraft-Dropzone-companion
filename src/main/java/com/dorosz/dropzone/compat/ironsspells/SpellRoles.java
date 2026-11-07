package com.dorosz.dropzone.compat.ironsspells;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import com.dorosz.dropzone.compat.SpellcastingIntegration.Role;

public final class SpellRoles {

    public record Entry(Role role, double maxRange) {}

    private static final double PROJECTILE_RANGE = 24.0D;
    private static final double LOBBED_RANGE = 20.0D;
    private static final double SHORT_RANGE = 16.0D;
    private static final double SLASH_RANGE = 7.0D;
    private static final double SELF_RANGE = 0.0D;

    private static final Map<String, Entry> TABLE = build();

    private SpellRoles() {}

    public static Entry forSpell(String spellId) {
        return TABLE.get(spellId);
    }

    public static Set<String> spellIds() {
        return TABLE.keySet();
    }

    private static Map<String, Entry> build() {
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
        table.put("irons_spellbooks:heal", new Entry(Role.HEAL, SELF_RANGE));
        table.put("irons_spellbooks:greater_heal", new Entry(Role.HEAL, SELF_RANGE));
        return table;
    }

    private static void attack(Map<String, Entry> table, String spellName, double maxRange) {
        table.put("irons_spellbooks:" + spellName, new Entry(Role.ATTACK, maxRange));
    }
}
