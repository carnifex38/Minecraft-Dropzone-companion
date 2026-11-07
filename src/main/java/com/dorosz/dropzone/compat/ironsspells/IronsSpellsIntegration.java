package com.dorosz.dropzone.compat.ironsspells;

import java.util.LinkedHashMap;
import java.util.Map;

import com.dorosz.dropzone.compat.OptionalModIntegration;
import com.dorosz.dropzone.entity.CompanionSpells;
import com.dorosz.dropzone.entity.ModEntityTypes;

import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import top.theillusivec4.curios.api.CuriosApi;

public final class IronsSpellsIntegration implements OptionalModIntegration {
    private final IronsSpellsBridge bridge = new IronsSpellsBridge();

    @Override
    public void activate() {
        this.bridge.probe();
        CompanionSpells.install(this.bridge);
    }

    @Override
    public String summary() {
        return "companions cast the attack, healing and support spells their combat profile allows from a spellbook worn in the Curios spellbook slot "
                + "or from a staff in hand, paying with their own mana and cooldowns";
    }

    @Override
    public Map<String, Boolean> selfChecks() {
        Map<String, Boolean> checks = new LinkedHashMap<>();
        checks.put("spellcasting bridge still enabled", CompanionSpells.isPresent());
        checks.put("every spell in the role table is registered and castable", SpellRoles.spellIds().stream().allMatch(IronsSpellsIntegration::isCastable));
        checks.put("companion type carries the mana attribute", DefaultAttributes.getSupplier(ModEntityTypes.COMPANION.get()).hasAttribute(AttributeRegistry.MAX_MANA));
        checks.put("datapack gives the companion a spellbook slot", CuriosApi.getEntitySlots(ModEntityTypes.COMPANION.get(), false).containsKey(IronsSpellsBridge.SPELLBOOK_SLOT));
        return checks;
    }

    private static boolean isCastable(String spellId) {
        AbstractSpell spell = SpellRegistry.getSpell(spellId);
        return spell != SpellRegistry.none() && (spell.getCastType() == CastType.INSTANT || spell.getCastType() == CastType.LONG);
    }
}
