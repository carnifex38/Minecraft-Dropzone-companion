package com.dorosz.dropzone.compat.sophisticatedbackpacks;

import java.util.LinkedHashMap;
import java.util.Map;

import com.dorosz.dropzone.compat.KnownModIds;
import com.dorosz.dropzone.compat.OptionalModIntegration;
import com.dorosz.dropzone.entity.CompanionBackpacks;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

public final class SophisticatedBackpacksIntegration implements OptionalModIntegration {
    public static final ResourceLocation BACKPACK_ITEM_ID = ResourceLocation.fromNamespaceAndPath(KnownModIds.SOPHISTICATED_BACKPACKS, "backpack");
    public static final String COMPANION_HANDLER_NAME = "dropzone_companion_backpack";

    private final SophisticatedBackpacksBridge bridge = new SophisticatedBackpacksBridge();

    @Override
    public void activate() {
        this.bridge.probe();
        this.bridge.registerInventoryHandler();
        CompanionBackpacks.install(this.bridge);
    }

    @Override
    public String summary() {
        return "a companion wearing a Sophisticated Backpack in its chest slot fills it before its own cargo, "
                + "works out of it on every job, and lets its owner open the backpack screen from the inventory";
    }

    @Override
    public Map<String, Boolean> selfChecks() {
        Map<String, Boolean> checks = new LinkedHashMap<>();
        checks.put("backpack bridge still enabled", CompanionBackpacks.isPresent());
        checks.put("companion inventory handler registered", this.bridge.isHandlerRegistered());
        checks.put("backpack item registered", BuiltInRegistries.ITEM.containsKey(BACKPACK_ITEM_ID));
        return checks;
    }
}
