package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.profiling.AiProfiler;

public final class CallerLabelProbe {
    private CallerLabelProbe() {}

    public static String label() {
        return AiProfiler.callerLabel();
    }
}
