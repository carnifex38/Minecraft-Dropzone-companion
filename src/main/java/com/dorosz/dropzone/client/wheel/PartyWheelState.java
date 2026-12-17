package com.dorosz.dropzone.client.wheel;

public final class PartyWheelState {
    public enum Phase {
        IDLE,
        HELD,
        OPEN,
        WAITING_FOR_RELEASE
    }

    public enum Transition {
        NONE,
        OPENED,
        TAPPED,
        RELEASED,
        CANCELLED,
        REFUSED
    }

    private final long holdThresholdMillis;
    private final long postCloseGraceMillis;
    private Phase phase = Phase.IDLE;
    private long pressedAtMillis;
    private long guardedUntilMillis;

    public PartyWheelState(long holdThresholdMillis, long postCloseGraceMillis) {
        this.holdThresholdMillis = holdThresholdMillis;
        this.postCloseGraceMillis = postCloseGraceMillis;
    }

    public Phase phase() {
        return this.phase;
    }

    public boolean isOpen() {
        return this.phase == Phase.OPEN;
    }

    public boolean guardsInteractions(long nowMillis) {
        return this.phase == Phase.HELD || this.phase == Phase.OPEN || nowMillis < this.guardedUntilMillis;
    }

    public Transition update(boolean keyDown, boolean interrupted, boolean canOpen, long nowMillis) {
        if (interrupted) {
            Phase before = this.phase;
            this.phase = keyDown ? Phase.WAITING_FOR_RELEASE : Phase.IDLE;
            if (before == Phase.OPEN) {
                this.guardedUntilMillis = nowMillis + this.postCloseGraceMillis;
                return Transition.CANCELLED;
            }
            return Transition.NONE;
        }
        switch (this.phase) {
            case IDLE:
                if (!keyDown) {
                    return Transition.NONE;
                }
                if (!canOpen) {
                    this.phase = Phase.WAITING_FOR_RELEASE;
                    return Transition.REFUSED;
                }
                this.phase = Phase.HELD;
                this.pressedAtMillis = nowMillis;
                return Transition.NONE;
            case HELD:
                if (!keyDown) {
                    this.phase = Phase.IDLE;
                    return Transition.TAPPED;
                }
                if (nowMillis - this.pressedAtMillis >= this.holdThresholdMillis) {
                    this.phase = Phase.OPEN;
                    return Transition.OPENED;
                }
                return Transition.NONE;
            case OPEN:
                if (!keyDown) {
                    this.phase = Phase.IDLE;
                    this.guardedUntilMillis = nowMillis + this.postCloseGraceMillis;
                    return Transition.RELEASED;
                }
                return Transition.NONE;
            case WAITING_FOR_RELEASE:
                if (!keyDown) {
                    this.phase = Phase.IDLE;
                }
                return Transition.NONE;
            default:
                throw new IllegalStateException("unhandled phase " + this.phase);
        }
    }
}
