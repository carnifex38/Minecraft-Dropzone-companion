package com.dorosz.dropzone.client.gui;

import static com.dorosz.dropzone.client.gui.GuiTheme.ACCENT_COLOR;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

final class ControlsGuideText {
    private static final int RGB_MASK = 0xFFFFFF;

    record Line(Item icon, Component text) {}

    private ControlsGuideText() {}

    static List<Line> lines(ControlsGuide.Section section) {
        List<Line> lines = new ArrayList<>();
        for (ControlsGuide.Step step : section.steps()) {
            Item icon = BuiltInRegistries.ITEM.get(ResourceLocation.parse(step.iconItemId()));
            switch (step.appearance(ControlsGuideText::isBound)) {
                case SHOWN -> lines.add(new Line(icon, Component.translatable(step.textKey(), keyNames(step).toArray())));
                case UNBOUND -> lines.add(new Line(icon, Component.translatable(step.unboundTextKey())));
                case HIDDEN -> { }
            }
        }
        return lines;
    }

    private static List<Component> keyNames(ControlsGuide.Step step) {
        List<Component> names = new ArrayList<>();
        for (String binding : step.shownBindings()) {
            names.add(Component.keybind(binding).withStyle(style -> style.withColor(TextColor.fromRgb(ACCENT_COLOR() & RGB_MASK))));
        }
        return names;
    }

    private static boolean isBound(String bindingName) {
        for (KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
            if (mapping.getName().equals(bindingName)) {
                return !mapping.isUnbound();
            }
        }
        return false;
    }
}
