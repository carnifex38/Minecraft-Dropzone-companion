package com.dorosz.dropzone.growth.data;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.growth.network.GrowthDefinitionsPayload;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class GrowthRegistry extends SimplePreparableReloadListener<GrowthLoader.Result> {
    private static final String RULES_DIRECTORY = "dropzone/growth/rules";
    private static final String PERK_DIRECTORY = "dropzone/growth/perk";
    private static final String TREE_DIRECTORY = "dropzone/growth/tree";

    private static volatile GrowthDefinitions current = GrowthDefinitions.EMPTY;

    public static GrowthDefinitions definitions() {
        return current;
    }

    public static long revision() {
        return current.revision();
    }

    public static void publish(GrowthDefinitions definitions) {
        current = definitions;
    }

    @Override
    protected GrowthLoader.Result prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        return GrowthLoader.load(
                read(resourceManager, RULES_DIRECTORY),
                read(resourceManager, PERK_DIRECTORY),
                read(resourceManager, TREE_DIRECTORY),
                modId -> ModList.get().isLoaded(modId)
        );
    }

    @Override
    protected void apply(GrowthLoader.Result result, ResourceManager resourceManager, ProfilerFiller profiler) {
        GrowthDefinitions published = result.definitions().withRevision(current.revision() + 1L);
        current = published;
        for (String problem : result.problems()) {
            Dropzone.LOGGER.error("Growth data: {}", problem);
        }
        for (String warning : result.warnings()) {
            Dropzone.LOGGER.warn("Growth data: {}", warning);
        }
        Dropzone.LOGGER.info(
                "Growth data revision {}: {} perks, {} trees, growth {}",
                published.revision(), published.perks().size(), published.trees().size(),
                published.rules().enabled() ? "enabled" : "disabled"
        );
        if (ServerLifecycleHooks.getCurrentServer() != null) {
            GrowthDefinitionsPayload payload = GrowthDefinitionsPayload.of(published);
            for (ServerPlayer player : ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayers()) {
                if (player.connection.hasChannel(GrowthDefinitionsPayload.TYPE)) {
                    PacketDistributor.sendToPlayer(player, payload);
                }
            }
        }
    }

    private static Map<String, JsonElement> read(ResourceManager resourceManager, String directory) {
        FileToIdConverter converter = FileToIdConverter.json(directory);
        Map<String, JsonElement> files = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> entry : converter.listMatchingResources(resourceManager).entrySet()) {
            ResourceLocation id = converter.fileToId(entry.getKey());
            try (Reader reader = entry.getValue().openAsReader()) {
                files.put(id.toString(), JsonParser.parseReader(reader));
            } catch (IOException | JsonParseException exception) {
                Dropzone.LOGGER.error("Growth data: couldn't read {} from {}: {}", entry.getKey(), directory, exception.getMessage());
            }
        }
        return files;
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new GrowthRegistry());
    }

    @SubscribeEvent
    static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.connection.hasChannel(GrowthDefinitionsPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, GrowthDefinitionsPayload.of(current));
        }
    }
}
