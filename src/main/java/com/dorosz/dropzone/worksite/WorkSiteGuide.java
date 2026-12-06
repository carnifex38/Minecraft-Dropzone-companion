package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.dorosz.dropzone.entity.WorkJob;

public final class WorkSiteGuide {
    public static final String TITLE_KEY = "dropzone.guide.worksite.title";
    public static final String INTRO_KEY = "dropzone.guide.worksite.intro";

    public record Text(String key, List<Integer> arguments) {}

    public record Step(String iconItemId, Text text) {}

    public record Section(String titleKey, List<Step> steps) {}

    private static final String MARKER_ICON = "dropzone:work_site_marker";

    private static final List<Section> SECTIONS = List.of(
            new Section("dropzone.guide.worksite.section.make", List.of(
                    step(MARKER_ICON, "dropzone.guide.worksite.make.craft"),
                    step("minecraft:grass_block", "dropzone.guide.worksite.make.place")
            )),
            new Section("dropzone.guide.worksite.section.setup", List.of(
                    step(MARKER_ICON, "dropzone.guide.worksite.setup.open"),
                    step("minecraft:crafting_table", "dropzone.guide.worksite.setup.job"),
                    step("minecraft:spyglass", "dropzone.guide.worksite.setup.size"),
                    step("minecraft:chest", "dropzone.guide.worksite.setup.chests", SiteStorageGeometry.RADIUS)
            )),
            new Section("dropzone.guide.worksite.section.start", List.of(
                    step("minecraft:red_bed", "dropzone.guide.worksite.start.home"),
                    step("minecraft:lever", "dropzone.guide.worksite.start.enable"),
                    step("minecraft:name_tag", "dropzone.guide.worksite.start.claim")
            )),
            new Section("dropzone.guide.worksite.section.sites", siteSteps())
    );

    private WorkSiteGuide() {}

    public static List<Section> sections() {
        return SECTIONS;
    }

    static Step siteStep(WorkJob job) {
        return switch (job) {
            case MINING -> step("minecraft:iron_pickaxe", "dropzone.guide.worksite.site.mining");
            case WOOD_CUTTING -> step("minecraft:iron_axe", "dropzone.guide.worksite.site.wood_cutting");
            case FARMING -> step("minecraft:wheat", "dropzone.guide.worksite.site.farming");
            case HUSBANDRY -> step("minecraft:egg", "dropzone.guide.worksite.site.husbandry");
            case FISHING -> step("minecraft:fishing_rod", "dropzone.guide.worksite.site.fishing");
            case CRAFTING -> step("minecraft:crafting_table", "dropzone.guide.worksite.site.crafting", WorkshopGeometry.RADIUS);
            case COOKING -> step("minecraft:smoker", "dropzone.guide.worksite.site.cooking", FurnaceSiteGeometry.RADIUS);
            case SMELTING -> step("minecraft:blast_furnace", "dropzone.guide.worksite.site.smelting", FurnaceSiteGeometry.RADIUS);
            case COURIER -> step("minecraft:chest_minecart", "dropzone.guide.worksite.site.courier");
        };
    }

    public static Set<String> translationKeys() {
        Set<String> keys = new LinkedHashSet<>(List.of(TITLE_KEY, INTRO_KEY));
        for (Section section : SECTIONS) {
            keys.add(section.titleKey());
            for (Step step : section.steps()) {
                keys.add(step.text().key());
            }
        }
        return keys;
    }

    private static List<Step> siteSteps() {
        List<Step> steps = new ArrayList<>();
        for (WorkJob job : WorkJob.values()) {
            steps.add(siteStep(job));
        }
        steps.add(step("minecraft:barrel", "dropzone.guide.worksite.site.storehouse"));
        return List.copyOf(steps);
    }

    private static Step step(String iconItemId, String textKey, Integer... arguments) {
        return new Step(iconItemId, new Text(textKey, List.of(arguments)));
    }
}
