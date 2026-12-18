package com.dorosz.dropzone.ai.mining;

public final class OreFamily {
    private static final String DEEPSLATE_PREFIX = "deepslate_";

    private OreFamily() {}

    public static String key(String blockPath) {
        return blockPath.startsWith(DEEPSLATE_PREFIX) ? blockPath.substring(DEEPSLATE_PREFIX.length()) : blockPath;
    }
}
