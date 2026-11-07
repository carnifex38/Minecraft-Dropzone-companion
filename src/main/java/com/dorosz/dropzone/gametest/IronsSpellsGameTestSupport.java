package com.dorosz.dropzone.gametest;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.dorosz.dropzone.compat.SpellcastingIntegration.Role;
import com.dorosz.dropzone.compat.ironsspells.SpellRoles;
import com.dorosz.dropzone.entity.CombatProfile;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.ISpellContainerMutable;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.capabilities.magic.CooldownInstance;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerCooldowns;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

final class IronsSpellsGameTestSupport {
    static final String DOCUMENTED_GIVE_ARGUMENT = "irons_spellbooks:iron_spell_book[irons_spellbooks:spell_container={maxSpells:6,spellWheel:true,mustEquip:false,data:["
            + "{id:\"irons_spellbooks:firebolt\",index:0,level:3},{id:\"irons_spellbooks:magic_missile\",index:1,level:3},"
            + "{id:\"irons_spellbooks:icicle\",index:2,level:3},{id:\"irons_spellbooks:heal\",index:3,level:3}]}]";
    static final String DOCUMENTED_CLERIC_GIVE_ARGUMENT = "irons_spellbooks:iron_spell_book[irons_spellbooks:spell_container={maxSpells:8,spellWheel:true,mustEquip:false,data:["
            + "{id:\"irons_spellbooks:blessing_of_life\",index:0,level:3},{id:\"irons_spellbooks:heal\",index:1,level:2},"
            + "{id:\"irons_spellbooks:healing_circle\",index:2,level:2},{id:\"irons_spellbooks:fortify\",index:3,level:1},"
            + "{id:\"irons_spellbooks:haste\",index:4,level:1},{id:\"irons_spellbooks:guiding_bolt\",index:5,level:3},"
            + "{id:\"irons_spellbooks:wisp\",index:6,level:3}]}]";
    static final String SAVED_GOLD_BOOK_ARGUMENT = "irons_spellbooks:gold_spell_book[irons_spellbooks:spell_container={maxSpells:8,spellWheel:true,mustEquip:true,data:["
            + "{id:\"irons_spellbooks:magic_missile\",index:0,level:1}]}]";

    private IronsSpellsGameTestSupport() {}

    static ItemStack parseItem(HolderLookup.Provider registries, String argument) {
        try {
            ItemParser.ItemResult parsed = new ItemParser(registries).parse(new StringReader(argument));
            return new ItemInput(parsed.item(), parsed.components()).createItemStack(1, false);
        } catch (CommandSyntaxException failure) {
            throw new IllegalStateException("the item argument does not parse: " + argument, failure);
        }
    }

    static List<String> spellIdsIn(ItemStack stack) {
        return ISpellContainer.get(stack).getActiveSpells().stream().map(slot -> slot.getSpell().getSpellId()).toList();
    }

    static ItemStack spellbookWith(int spellLevel, String... spellIds) {
        ItemStack book = new ItemStack(ItemRegistry.IRON_SPELL_BOOK.get());
        ISpellContainerMutable container = ISpellContainer.create(Math.max(spellIds.length, 1), true, false).mutableCopy();
        for (String spellId : spellIds) {
            container.addSpell(SpellRegistry.getSpell(spellId), spellLevel, false);
        }
        ISpellContainer.set(book, container.toImmutable());
        return book;
    }

    static ItemStack staffWith(int spellLevel, String spellId) {
        ItemStack staff = new ItemStack(ItemRegistry.GRAYBEARD_STAFF.get());
        ISpellContainerMutable container = ISpellContainer.create(1, false, true).mutableCopy();
        container.addSpell(SpellRegistry.getSpell(spellId), spellLevel, false);
        ISpellContainer.set(staff, container.toImmutable());
        return staff;
    }

    static List<String> spellIdsWithRole(Role role) {
        return spellIdsWithRole(CombatProfile.SPELLCASTER, role);
    }

    static List<String> spellIdsWithRole(CombatProfile profile, Role role) {
        return SpellRoles.table(profile).entrySet().stream()
                .filter(entry -> entry.getValue().role() == role)
                .map(Map.Entry::getKey)
                .toList();
    }

    static void trimCooldownsTo(LivingEntity caster, int maxTicks) {
        PlayerCooldowns cooldowns = MagicData.getPlayerMagicData(caster).getPlayerCooldowns();
        int excess = 0;
        for (CooldownInstance cooldown : cooldowns.getSpellCooldowns().values()) {
            excess = Math.max(excess, cooldown.getCooldownRemaining() - maxTicks);
        }
        if (excess > 0) {
            cooldowns.tick(excess);
        }
    }

    static int manaCost(String spellId, int level) {
        return SpellRegistry.getSpell(spellId).getManaCost(level);
    }

    static float mana(LivingEntity caster) {
        return MagicData.getPlayerMagicData(caster).getMana();
    }

    static void setMana(LivingEntity caster, float mana) {
        MagicData.getPlayerMagicData(caster).setMana(mana);
    }

    static double maxMana(LivingEntity caster) {
        return caster.getAttributeValue(AttributeRegistry.MAX_MANA);
    }

    static void raiseMaxMana(LivingEntity caster, double maxMana) {
        caster.getAttribute(AttributeRegistry.MAX_MANA).setBaseValue(maxMana);
        setMana(caster, (float) maxMana);
    }

    record TimedSpell(String id, Role role) {}

    private static Set<String> shippedCastAnimationNames() {
        try (InputStream stream = AbstractSpell.class.getResourceAsStream("/assets/irons_spellbooks/player_animations/casting_animations.json")) {
            if (stream == null) {
                throw new IllegalStateException("Iron's Spells 'n Spellbooks no longer ships its player cast animation file");
            }
            JsonObject file = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            return new HashSet<>(file.getAsJsonObject("animations").keySet());
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static List<AnimationHolder> castAnimationsOf(AbstractSpell spell) {
        return List.of(spell.getCastStartAnimation(), spell.getCastFinishAnimation());
    }

    static List<String> castAnimationsMissingFromIronsFile() {
        Set<String> shipped = shippedCastAnimationNames();
        List<String> missing = new ArrayList<>();
        for (String spellId : SpellRoles.spellIds()) {
            for (AnimationHolder holder : castAnimationsOf(SpellRegistry.getSpell(spellId))) {
                holder.getForPlayer()
                        .filter(animation -> !holder.isPass && !shipped.contains(animation.getPath()))
                        .ifPresent(animation -> missing.add(spellId + " -> " + animation));
            }
        }
        return missing;
    }

    static int castAnimationCountInTheTables() {
        int count = 0;
        for (String spellId : SpellRoles.spellIds()) {
            for (AnimationHolder holder : castAnimationsOf(SpellRegistry.getSpell(spellId))) {
                if (!holder.isPass && holder.getForPlayer().isPresent()) {
                    count++;
                }
            }
        }
        return count;
    }

    static TimedSpell firstTimedSpell() {
        return SpellRoles.table(CombatProfile.SPELLCASTER).entrySet().stream()
                .filter(entry -> SpellRegistry.getSpell(entry.getKey()).getCastType() == CastType.LONG)
                .map(entry -> new TimedSpell(entry.getKey(), entry.getValue().role()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the Spellcaster table has no timed spell"));
    }

    static final class ManaWatch {
        private final LivingEntity caster;
        private boolean sawFullPool;
        private boolean spent;

        ManaWatch(LivingEntity caster) {
            this.caster = caster;
            setMana(caster, (float) maxMana(caster));
        }

        void sample() {
            if (mana(this.caster) >= maxMana(this.caster) - 0.5D) {
                this.sawFullPool = true;
            } else if (this.sawFullPool) {
                this.spent = true;
            }
        }

        boolean spent() {
            return this.spent;
        }
    }

    static void markSavedAsCasting(LivingEntity caster, String spellId) {
        MagicData.getPlayerMagicData(caster).getSyncedData().setIsCasting(true, spellId, 1, "mainhand");
    }

    static boolean isMarkedAsCasting(LivingEntity caster) {
        return MagicData.getPlayerMagicData(caster).isCasting();
    }
}
