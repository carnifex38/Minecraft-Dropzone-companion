package com.dorosz.dropzone.client.skin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Companion Customization - client-only, static holder (same "plain static holder" shape as
 * DebugSettings) for the skin preset gallery. Scans {@code &lt;gamedir&gt;/dropzone/skins/classic/}
 * and {@code .../slim/} for PNG files - Peter's own pick (via AskUserQuestion) of "two subfolders"
 * over a filename-prefix convention. Model variant is derived ENTIRELY from which subfolder a
 * file was found in - never a separate flag to keep in sync.
 *
 * Verified against real decompiled source before design: FMLPaths.GAMEDIR (real NeoForge
 * game-directory API, confirmed on this project's compile classpath via javap - no build.gradle
 * change needed), NativeImage.read(InputStream) / new DynamicTexture(NativeImage) /
 * TextureManager.register(ResourceLocation, AbstractTexture) (real vanilla runtime-texture-load
 * APIs), and ResourceLocation.validPathChar's real [a-z0-9/._-] restriction (raw filenames -
 * spaces, uppercase - are sanitized before being used in a skin id/ResourceLocation, never
 * trusted as-is).
 *
 * Scan timing is lazy: (re)run on every Customize-tab (re)open and on an explicit "Refresh"
 * click (see CompanionScreen.buildCustomizeTab()), not a client-startup hook - avoids
 * unconditional cost for a feature that might never be opened, and means a newly-dropped file
 * shows up without a full game restart, the least-new-machinery way to satisfy Peter's own "just
 * drop a file in" framing (no file-watcher, no background polling needed).
 *
 * A skin id, once its texture has been uploaded to the GPU once, is never re-uploaded by a later
 * scan() even if the id is still present (cheap re-scans) - and simply drops out of entries() if
 * its file goes missing on a later scan (mid-session deletion), which is exactly what
 * SkinLibrary.textureFor()/isSlim() need to fall back correctly without any explicit cleanup:
 * the already-registered GPU texture becomes unreferenced but harmless (a few KB, same lifetime
 * as any other cached texture, freed on game exit) rather than something this class needs to
 * track and dispose of mid-session.
 */
public final class SkinLibrary {
    private SkinLibrary() {}

    public record SkinEntry(String id, boolean slim, String displayName, ResourceLocation texture) {}

    /** The same real texture CompanionRenderer already hardcoded before this feature existed -
     *  the deliberate, single fallback for "no skin chosen," "chosen but this client doesn't have
     *  the file" (the real, named multiplayer limitation - see the plan's own doc comment), and
     *  "chosen but the file was since deleted." Never a missing-texture glitch, never a crash. */
    public static final ResourceLocation DEFAULT_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    private static final String CLASSIC_DIR = "classic";
    private static final String SLIM_DIR = "slim";

    private static final Map<String, SkinEntry> ENTRIES = new LinkedHashMap<>();
    /** Ids whose texture has already been uploaded to the GPU in this JVM session - see this
     *  class's own doc comment for why a re-scan never re-uploads an already-known id. */
    private static final Set<String> REGISTERED_TEXTURE_IDS = ConcurrentHashMap.newKeySet();

    /** (Re)scans both subfolders, auto-creating either one that's missing. Safe to call
     *  repeatedly (tab open, Refresh click) - see this class's own doc comment for the
     *  re-upload-avoidance/stale-entry-drop behavior. */
    public static void scan() {
        Path skinsRoot = FMLPaths.GAMEDIR.get().resolve("dropzone").resolve("skins");
        Map<String, SkinEntry> found = new TreeMap<>();
        scanVariant(skinsRoot.resolve(CLASSIC_DIR), false, found);
        scanVariant(skinsRoot.resolve(SLIM_DIR), true, found);

        ENTRIES.clear();
        ENTRIES.putAll(found);
    }

    private static void scanVariant(Path dir, boolean slim, Map<String, SkinEntry> found) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            Dropzone.LOGGER.warn("[dropzone] could not create skin folder {}: {}", dir, e.getMessage());
            return;
        }

        // Filtered in code rather than via a DirectoryStream glob - a glob's case-sensitivity
        // depends on the underlying filesystem (matches "MyFile.PNG" on Windows for free, but
        // would need every case permutation spelled out to behave the same on Linux/macOS), so a
        // plain case-insensitive endsWith() check here is the actually-portable choice.
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, Files::isRegularFile)) {
            for (Path file : stream) {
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
                ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "skin/" + id);

                if (!REGISTERED_TEXTURE_IDS.contains(id)) {
                    if (!loadAndRegister(file, texture)) {
                        continue; // unreadable PNG - skip this one file, not the whole scan
                    }
                    REGISTERED_TEXTURE_IDS.add(id);
                }
                found.put(id, new SkinEntry(id, slim, stem, texture));
            }
        } catch (IOException e) {
            Dropzone.LOGGER.warn("[dropzone] could not list skin folder {}: {}", dir, e.getMessage());
        }
    }

    private static boolean loadAndRegister(Path file, ResourceLocation texture) {
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage image = NativeImage.read(in);
            Minecraft.getInstance().getTextureManager().register(texture, new DynamicTexture(image));
            return true;
        } catch (IOException e) {
            Dropzone.LOGGER.warn("[dropzone] skipping unreadable skin file {}: {}", file, e.getMessage());
            return false;
        }
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    /** Lower-cases and replaces any character ResourceLocation.validPathChar() would reject with
     *  '_' - raw filenames (spaces, uppercase, etc.) are never trusted as-is. */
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

    /** false (classic) if the id is empty (no skin ever chosen) or doesn't resolve on THIS
     *  client - see this class's own doc comment for the deliberate multiplayer fallback. */
    public static boolean isSlim(CompanionEntity entity) {
        return get(entity.getSkinId()).map(SkinEntry::slim).orElse(false);
    }

    public static ResourceLocation textureFor(CompanionEntity entity) {
        return get(entity.getSkinId()).map(SkinEntry::texture).orElse(DEFAULT_TEXTURE);
    }
}
