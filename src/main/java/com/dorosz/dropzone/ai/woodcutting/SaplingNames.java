package com.dorosz.dropzone.ai.woodcutting;

import java.util.Optional;

final class SaplingNames {
    private SaplingNames() {}

    private static final String STRIPPED_PREFIX = "stripped_";
    private static final String[] TRUNK_SUFFIXES = {"_log", "_wood"};
    private static final String SAPLING_SUFFIX = "_sapling";

    static Optional<String> saplingPathFor(String trunkPath) {
        String path = trunkPath.startsWith(STRIPPED_PREFIX) ? trunkPath.substring(STRIPPED_PREFIX.length()) : trunkPath;
        for (String suffix : TRUNK_SUFFIXES) {
            if (path.endsWith(suffix) && path.length() > suffix.length()) {
                return Optional.of(path.substring(0, path.length() - suffix.length()) + SAPLING_SUFFIX);
            }
        }
        return Optional.empty();
    }

    static boolean namesASapling(String blockPath) {
        return blockPath.endsWith(SAPLING_SUFFIX) && blockPath.length() > SAPLING_SUFFIX.length();
    }
}
