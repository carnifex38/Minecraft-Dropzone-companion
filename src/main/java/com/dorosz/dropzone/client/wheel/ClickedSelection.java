package com.dorosz.dropzone.client.wheel;

import javax.annotation.Nullable;

public final class ClickedSelection {
    @Nullable
    private WheelHit clicked;

    public void clicked(WheelHit hit) {
        this.clicked = hit;
    }

    public void cursorOver(WheelHit hit) {
        if (this.clicked != null && !this.clicked.equals(hit)) {
            this.clicked = null;
        }
    }

    public boolean releaseRepeatsTheClick(WheelHit hit) {
        return this.clicked != null && this.clicked.equals(hit);
    }

    public void reset() {
        this.clicked = null;
    }
}
