package com.dorosz.dropzone.client.skin;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.Dropzone;
import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

public final class RemoteSkinCache {
    private RemoteSkinCache() {}

    private static final long RETRY_COOLDOWN_MILLIS = 60_000L;
    private static final int CONNECT_TIMEOUT_MILLIS = 8_000;
    private static final int READ_TIMEOUT_MILLIS = 10_000;

    private static final Map<String, ResourceLocation> RESOLVED = new ConcurrentHashMap<>();
    private static final Set<String> IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static final Map<String, Long> RETRY_AFTER = new ConcurrentHashMap<>();

    public static Optional<ResourceLocation> textureFor(String url) {
        ResourceLocation resolved = RESOLVED.get(url);
        if (resolved != null) {
            return Optional.of(resolved);
        }

        Long retryAfter = RETRY_AFTER.get(url);
        if (retryAfter != null) {
            if (System.currentTimeMillis() < retryAfter) {
                return Optional.empty();
            }
            RETRY_AFTER.remove(url);
        }

        if (IN_FLIGHT.add(url)) {
            CompletableFuture.runAsync(() -> download(url), Util.backgroundExecutor());
        }
        return Optional.empty();
    }

    private static void download(String url) {
        try {
            HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL()
                    .openConnection(Minecraft.getInstance().getProxy());
            connection.setDoInput(true);
            connection.setInstanceFollowRedirects(true);
            connection.setConnectTimeout(CONNECT_TIMEOUT_MILLIS);
            connection.setReadTimeout(READ_TIMEOUT_MILLIS);

            int status = connection.getResponseCode();
            if (status / 100 != 2) {
                Dropzone.LOGGER.warn("[dropzone] custom skin download failed (HTTP {}): {}", status, url);
                fail(url);
                return;
            }

            NativeImage decoded;
            try (InputStream in = connection.getInputStream()) {
                decoded = NativeImage.read(in);
            }

            NativeImage prepared = normalize(decoded);
            if (prepared == null) {
                Dropzone.LOGGER.warn("[dropzone] custom skin has an unsupported size (expected 64x64 or 64x32): {}", url);
                fail(url);
                return;
            }

            ResourceLocation location = textureLocation(url);
            Minecraft.getInstance().execute(() -> register(url, location, prepared));
        } catch (IOException | RuntimeException e) {
            Dropzone.LOGGER.warn("[dropzone] failed to download custom skin from {}: {}", url, e.getMessage());
            fail(url);
        }
    }

    private static NativeImage normalize(NativeImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (width != 64 || (height != 64 && height != 32)) {
            image.close();
            return null;
        }
        if (height == 64) {
            return image;
        }
        NativeImage upgraded = new NativeImage(64, 64, true);
        upgraded.copyFrom(image);
        image.close();
        upgraded.fillRect(0, 32, 64, 32, 0);
        return upgraded;
    }

    private static void register(String url, ResourceLocation location, NativeImage image) {
        try {
            Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(image));
            RESOLVED.put(url, location);
        } catch (RuntimeException e) {
            Dropzone.LOGGER.warn("[dropzone] failed to register custom skin texture for {}: {}", url, e.getMessage());
            image.close();
            RETRY_AFTER.put(url, System.currentTimeMillis() + RETRY_COOLDOWN_MILLIS);
        } finally {
            IN_FLIGHT.remove(url);
        }
    }

    private static void fail(String url) {
        RETRY_AFTER.put(url, System.currentTimeMillis() + RETRY_COOLDOWN_MILLIS);
        IN_FLIGHT.remove(url);
    }

    private static ResourceLocation textureLocation(String url) {
        return ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "custom_skin/" + sha1(url));
    }

    private static String sha1(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
