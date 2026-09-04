package com.dorosz.dropzone.ai;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.mojang.authlib.GameProfile;

import net.minecraft.server.level.ServerLevel;

import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

public final class CompanionFakePlayer {
    private CompanionFakePlayer() {}

    private static final Map<String, GameProfile> PROFILES = new ConcurrentHashMap<>();

    public static FakePlayer resolve(CompanionEntity companion, ServerLevel level, String label) {
        String key = label + "-" + companion.getUUID();
        GameProfile profile = PROFILES.computeIfAbsent(key, k -> new GameProfile(UUID.nameUUIDFromBytes(k.getBytes()), "[" + label + "]"));
        FakePlayer player = FakePlayerFactory.get(level, profile);
        player.setPos(companion.getX(), companion.getY(), companion.getZ());
        return player;
    }

    public static void forget(CompanionEntity companion, String label) {
        PROFILES.remove(label + "-" + companion.getUUID());
    }
}
