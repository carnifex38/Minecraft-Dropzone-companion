package com.dorosz.dropzone.client.overlay;

import java.lang.reflect.Method;

public final class ShaderPackInUse {
    private static final String IRIS_API_CLASS = "net.irisshaders.iris.api.v0.IrisApi";

    private static boolean looked;
    private static Object irisApi;
    private static Method isShaderPackInUse;

    private ShaderPackInUse() {}

    public static boolean now() {
        if (!looked) {
            looked = true;
            lookForIris();
        }
        if (isShaderPackInUse == null) {
            return false;
        }
        try {
            return (boolean) isShaderPackInUse.invoke(irisApi);
        } catch (ReflectiveOperationException | RuntimeException failed) {
            isShaderPackInUse = null;
            return false;
        }
    }

    private static void lookForIris() {
        try {
            Class<?> api = Class.forName(IRIS_API_CLASS);
            irisApi = api.getMethod("getInstance").invoke(null);
            isShaderPackInUse = api.getMethod("isShaderPackInUse");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError absent) {
            isShaderPackInUse = null;
        }
    }
}
