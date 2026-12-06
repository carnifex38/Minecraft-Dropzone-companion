package com.dorosz.dropzone.entity;

public record WorkJobSettings(int fieldIndex, int[] sliderIndices, boolean[] taskToggles) {
    public static final WorkJobSettings EMPTY = new WorkJobSettings(0, new int[0], new boolean[0]);

    public boolean isTaskToggleOn(WorkJob job, int toggleIndex) {
        if (toggleIndex >= 0 && toggleIndex < this.taskToggles.length) {
            return this.taskToggles[toggleIndex];
        }
        return job.defaultTaskToggle(toggleIndex);
    }

    public WorkJobSettings withTaskToggle(WorkJob job, int toggleIndex, boolean on) {
        if (toggleIndex < 0 || toggleIndex >= job.taskToggleCount()) {
            return this;
        }
        boolean[] updated = new boolean[Math.max(this.taskToggles.length, job.taskToggleCount())];
        for (int i = 0; i < updated.length; i++) {
            updated[i] = this.isTaskToggleOn(job, i);
        }
        updated[toggleIndex] = on;
        return new WorkJobSettings(this.fieldIndex, this.sliderIndices, updated);
    }

    public String encode() {
        StringBuilder builder = new StringBuilder();
        builder.append(this.fieldIndex).append(';');
        for (int i = 0; i < this.sliderIndices.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(this.sliderIndices[i]);
        }
        builder.append(';');
        for (int i = 0; i < this.taskToggles.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(this.taskToggles[i]);
        }
        return builder.toString();
    }

    public static WorkJobSettings decode(String raw) {
        String[] parts = raw.split(";", -1);
        if (parts.length != 3) {
            return EMPTY;
        }
        try {
            int fieldIndex = Integer.parseInt(parts[0]);
            int[] sliderIndices = parseInts(parts[1]);
            boolean[] taskToggles = parseBooleans(parts[2]);
            return new WorkJobSettings(fieldIndex, sliderIndices, taskToggles);
        } catch (NumberFormatException ignored) {
            return EMPTY;
        }
    }

    private static int[] parseInts(String csv) {
        if (csv.isEmpty()) {
            return new int[0];
        }
        String[] parts = csv.split(",");
        int[] values = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            values[i] = Integer.parseInt(parts[i]);
        }
        return values;
    }

    private static boolean[] parseBooleans(String csv) {
        if (csv.isEmpty()) {
            return new boolean[0];
        }
        String[] parts = csv.split(",");
        boolean[] values = new boolean[parts.length];
        for (int i = 0; i < parts.length; i++) {
            values[i] = Boolean.parseBoolean(parts[i]);
        }
        return values;
    }
}
