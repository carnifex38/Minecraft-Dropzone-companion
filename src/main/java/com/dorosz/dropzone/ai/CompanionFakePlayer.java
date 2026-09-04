package com.dorosz.dropzone.ai;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.mojang.authlib.GameProfile;

import net.minecraft.server.level.ServerLevel;

import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

public final class CompanionFakePlayer {
    private CompanionFakePlayer() {}

    public static FakePlayer resolve(CompanionEntity companion, ServerLevel level, String label) {
        String key = label + "-" + companion.getUUID();
        GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)), "[" + label + "]");
        FakePlayer player = FakePlayerFactory.get(level, profile);
        player.setPos(companion.getX(), companion.getY(), companion.getZ());
        return player;
    }
}
