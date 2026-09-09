package com.dorosz.dropzone.entity;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.Event;

public class CompanionInfoPanelEvent extends Event {
    public record Entry(Component label, Component value) {
    }

    private final CompanionEntity companion;
    private final List<Entry> entries = new ArrayList<>();

    public CompanionInfoPanelEvent(CompanionEntity companion) {
        this.companion = companion;
    }

    public CompanionEntity getCompanion() {
        return this.companion;
    }

    public void addEntry(Component label, Component value) {
        this.entries.add(new Entry(label, value));
    }

    public List<Entry> getEntries() {
        return List.copyOf(this.entries);
    }
}
