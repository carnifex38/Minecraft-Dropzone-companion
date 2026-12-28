package com.dorosz.dropzone.client.skin;

import com.dorosz.dropzone.config.DropzoneServerConfig;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.skin.BuiltInSkins;
import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;

public final class SkinLibrary {
    private SkinLibrary() {}

    public record SkinEntry(String id, boolean slim, String displayName, ResourceLocation texture) {}

    public static final ResourceLocation DEFAULT_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    private static final String CLASSIC_DIR = BuiltInSkins.CLASSIC_VARIANT;
    private static final String SLIM_DIR = BuiltInSkins.SLIM_VARIANT;

    private static final Map<String, SkinEntry> ENTRIES = new LinkedHashMap<>();

    private static final Set<String> REGISTERED_TEXTURE_IDS = ConcurrentHashMap.newKeySet();

    public static void scan() {
        Path skinsRoot = FMLPaths.GAMEDIR.get().resolve("dropzone").resolve("skins");
        Map<String, SkinEntry> found = new TreeMap<>();
        Set<String> loaded = new HashSet<>();
        scanVariant(skinsRoot.resolve(CLASSIC_DIR), false, found, loaded);
        scanVariant(skinsRoot.resolve(SLIM_DIR), true, found, loaded);
        addBuiltInSkinsNotReplacedByAFile(found);

        Minecraft minecraft = Minecraft.getInstance();
        for (String id : Set.copyOf(REGISTERED_TEXTURE_IDS)) {
            if (!loaded.contains(id)) {
                minecraft.getTextureManager().release(textureLocation(id));
                REGISTERED_TEXTURE_IDS.remove(id);
            }
        }

        ENTRIES.clear();
        ENTRIES.putAll(found);
    }

    private static void addBuiltInSkinsNotReplacedByAFile(Map<String, SkinEntry> found) {
        for (BuiltInSkins.BuiltInSkin skin : BuiltInSkins.ALL) {
            found.computeIfAbsent(skin.id(), id -> new SkinEntry(id, skin.slim(), skin.displayName(),
                    ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, skin.texturePath())));
        }
    }

    private static void scanVariant(Path dir, boolean slim, Map<String, SkinEntry> found, Set<String> loaded) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            Dropzone.LOGGER.warn("[dropzone] could not create skin folder {}: {}", dir, e.getMessage());
            return;
        }

        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, Files::isRegularFile)) {
            stream.forEach(files::add);
        } catch (IOException e) {
            Dropzone.LOGGER.warn("[dropzone] could not list skin folder {}: {}", dir, e.getMessage());
            return;
        }
        files.sort(Comparator.comparing(
                file -> file.getFileName().toString(),
                String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder())
        ));

        for (Path file : files) {
            try {
                String fileName = file.getFileName().toString();
                if (!fileName.toLowerCase(Locale.ROOT).endsWith(".png")) {
                    continue;
                }
                String stem = stripExtension(fileName);
                String sanitizedStem = sanitize(stem);
                if (sanitizedStem.isEmpty()) {
                    Dropzone.LOGGER.warn("[dropzone] skipping skin file with no usable characters after sanitizing: {}", file);
                    continue;
                }
                String id = (slim ? SLIM_DIR : CLASSIC_DIR) + "/" + sanitizedStem;
                if (found.containsKey(id)) {
                    Dropzone.LOGGER.warn("[dropzone] skipping skin {} because its id collides with {}", file, found.get(id).displayName());
                    continue;
                }
                ResourceLocation texture = textureLocation(id);

                if (!loadAndRegister(file, texture)) {
                    continue;
                }
                REGISTERED_TEXTURE_IDS.add(id);
                loaded.add(id);
                found.put(id, new SkinEntry(id, slim, stem, texture));
            } catch (RuntimeException e) {
                Dropzone.LOGGER.warn("[dropzone] skipping invalid skin file {}: {}", file, e.getMessage());
            }
        }
    }

    private static boolean loadAndRegister(Path file, ResourceLocation texture) {
        NativeImage image = null;
        DynamicTexture dynamicTexture = null;
        try (InputStream in = Files.newInputStream(file)) {
            image = NativeImage.read(in);
            dynamicTexture = new DynamicTexture(image);
            Minecraft.getInstance().getTextureManager().register(texture, dynamicTexture);
            return true;
        } catch (IOException | RuntimeException e) {
            if (dynamicTexture != null) {
                dynamicTexture.close();
            } else if (image != null) {
                image.close();
            }
            Dropzone.LOGGER.warn("[dropzone] skipping unreadable skin file {}: {}", file, e.getMessage());
            return false;
        }
    }

    private static ResourceLocation textureLocation(String id) {
        return ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "skin/" + id);
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static String sanitize(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (char c : raw.toLowerCase(Locale.ROOT).toCharArray()) {
            sb.append(ResourceLocation.validPathChar(c) ? c : '_');
        }
        return sb.toString();
    }

    public static Collection<SkinEntry> entries() {
        return ENTRIES.values();
    }

    public static Optional<SkinEntry> get(String id) {
        return Optional.ofNullable(ENTRIES.get(id));
    }

    private static boolean wearsASkinFromALink(CompanionEntity entity) {
        return !entity.getSkinUrl().isEmpty() && DropzoneServerConfig.allowsSkinsFromLinks();
    }

    public static boolean isSlim(CompanionEntity entity) {
        if (wearsASkinFromALink(entity)) {
            return entity.isSkinUrlSlim();
        }
        return resolve(entity).map(SkinEntry::slim).orElse(false);
    }

    public static ResourceLocation textureFor(CompanionEntity entity) {
        if (wearsASkinFromALink(entity)) {
            return RemoteSkinCache.textureFor(entity.getSkinUrl()).orElse(DEFAULT_TEXTURE);
        }
        return resolve(entity).map(SkinEntry::texture).orElse(DEFAULT_TEXTURE);
    }

    public static ResourceLocation textureFor(String skinId, String skinUrl) {
        if (!skinUrl.isEmpty() && DropzoneServerConfig.allowsSkinsFromLinks()) {
            return RemoteSkinCache.textureFor(skinUrl).orElse(DEFAULT_TEXTURE);
        }
        return get(skinId).map(SkinEntry::texture).orElse(DEFAULT_TEXTURE);
    }

    private static Optional<SkinEntry> resolve(CompanionEntity entity) {
        Optional<SkinEntry> chosen = get(entity.getSkinId());
        if (chosen.isEmpty() && entity.isAutoSkinEnabled()) {
            chosen = pickAutoSkin(entity.getUUID());
        }
        return chosen;
    }

    private static Optional<SkinEntry> pickAutoSkin(UUID companionId) {
        List<SkinEntry> available = List.copyOf(ENTRIES.values());
        if (available.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(available.get(Math.floorMod(companionId.hashCode(), available.size())));
    }
}
