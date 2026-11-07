package com.dorosz.dropzone.compat.curios;

import java.util.LinkedHashMap;
import java.util.Map;

import com.dorosz.dropzone.compat.OptionalModIntegration;
import com.dorosz.dropzone.entity.CompanionAccessories;
import com.dorosz.dropzone.entity.ModEntityTypes;

import top.theillusivec4.curios.api.CuriosApi;

public final class CuriosIntegration implements OptionalModIntegration {
    private final CuriosBridge bridge = new CuriosBridge();

    @Override
    public void activate() {
        this.bridge.probe();
        CompanionAccessories.install(this.bridge);
    }

    @Override
    public String summary() {
        return "companions get Curios slots from this mod's datapack, wear what fits with the effects and models Curios gives it, "
                + "their owner manages the slots from a Curios screen reached through the inventory, "
                + "and a Sophisticated Backpack worn in the back slot works as cargo";
    }

    @Override
    public Map<String, Boolean> selfChecks() {
        Map<String, Boolean> checks = new LinkedHashMap<>();
        checks.put("accessory bridge still enabled", CompanionAccessories.isPresent());
        checks.put("datapack gives the companion curio slots", !CuriosApi.getEntitySlots(ModEntityTypes.COMPANION.get(), false).isEmpty());
        return checks;
    }
}
