package com.github.orb1979.reversewebcam.domain;

public enum State {
    PENDING,
    STARTED,
    COMPLETED,
    FAILED,
    CANCELLED;

    /** Whether a Worker still has work to do. */
    public boolean isActive() {
        return this == PENDING || this == STARTED;
    }
}
