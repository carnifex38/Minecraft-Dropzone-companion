package com.dorosz.dropzone.client.skin;

import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.SpiderCompanionEntity;
import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FastColor;

public final class SpiderTintTextureCache {
    public static final ResourceLocation BASE_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/spider/spider.png");

    private static final int MAX_TEXTURES = 64;
    private static final Map<Integer, ResourceLocation> TEXTURES = new LinkedHashMap<>(16, 0.75F, true);

    private static boolean generationUnavailable;

    private SpiderTintTextureCache() {}

    public static ResourceLocation textureFor(SpiderCompanionEntity spider) {
        int tint = spider.getTint();
        if (tint == SpiderCompanionEntity.DEFAULT_TINT || generationUnavailable) {
            return BASE_TEXTURE;
        }
        ResourceLocation cached = TEXTURES.get(tint);
        if (cached != null) {
            return cached;
        }
        ResourceLocation generated = generate(tint);
        if (generated == null) {
            generationUnavailable = true;
            return BASE_TEXTURE;
        }
        evictOldestTexture();
        TEXTURES.put(tint, generated);
        return generated;
    }

    public static void clear() {
        if (TEXTURES.isEmpty()) {
            generationUnavailable = false;
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        for (ResourceLocation texture : TEXTURES.values()) {
            minecraft.getTextureManager().release(texture);
        }
        TEXTURES.clear();
        generationUnavailable = false;
    }

    @Nullable
    private static ResourceLocation generate(int tint) {
        NativeImage image = null;
        DynamicTexture dynamicTexture = null;
        try {
            Resource resource = Minecraft.getInstance().getResourceManager().getResource(BASE_TEXTURE).orElseThrow();
            try (InputStream input = resource.open()) {
                image = NativeImage.read(input);
            }
            recolor(image, tint);
            ResourceLocation location = textureLocation(tint);
            dynamicTexture = new DynamicTexture(image);
            Minecraft.getInstance().getTextureManager().register(location, dynamicTexture);
            return location;
        } catch (IOException | RuntimeException e) {
            if (dynamicTexture != null) {
                dynamicTexture.close();
            } else if (image != null) {
                image.close();
            }
            Dropzone.LOGGER.warn("[dropzone] could not generate spider tint texture: {}", e.getMessage());
            return null;
        }
    }

    private static void recolor(NativeImage image, int tint) {
        int tintRed = tint >> 16 & 0xFF;
        int tintGreen = tint >> 8 & 0xFF;
        int tintBlue = tint & 0xFF;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int source = image.getPixelRGBA(x, y);
                int shade = Math.max(
                        FastColor.ABGR32.red(source),
                        Math.max(FastColor.ABGR32.green(source), FastColor.ABGR32.blue(source))
                );
                int red = shade * tintRed / 0xFF;
                int green = shade * tintGreen / 0xFF;
                int blue = shade * tintBlue / 0xFF;
                image.setPixelRGBA(x, y, FastColor.ABGR32.color(FastColor.ABGR32.alpha(source), blue, green, red));
            }
        }
    }

    private static void evictOldestTexture() {
        if (TEXTURES.size() < MAX_TEXTURES) {
            return;
        }
        Iterator<ResourceLocation> iterator = TEXTURES.values().iterator();
        ResourceLocation oldest = iterator.next();
        iterator.remove();
        Minecraft.getInstance().getTextureManager().release(oldest);
    }

    private static ResourceLocation textureLocation(int tint) {
        return ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "spider_tint/" + String.format("%06x", tint));
    }
}
