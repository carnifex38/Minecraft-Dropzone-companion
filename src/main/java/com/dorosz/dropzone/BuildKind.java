package com.dorosz.dropzone;

public final class BuildKind {
    public static final String DEVELOPMENT_MARKER = "/dropzone_development_build.marker";

    private static final boolean DEVELOPMENT = BuildKind.class.getResource(DEVELOPMENT_MARKER) != null;

    private BuildKind() {
    }

    public static boolean hasDebugTools() {
        return DEVELOPMENT;
    }
}
