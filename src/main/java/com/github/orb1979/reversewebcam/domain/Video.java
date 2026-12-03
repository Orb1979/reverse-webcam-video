package com.github.orb1979.reversewebcam.domain;

import java.util.function.Supplier;

public record Video(String id, boolean hasReversedVideo, boolean cancelled) {

    public boolean isCompleted() {
        return hasReversedVideo && !cancelled;
    }

    /**
     * A Stop outranks a Reversed Video, which a Worker may still have written while being removed.
     * The Worker is consulted only while neither has settled the State for good.
     */
    public State state(Supplier<State> workerState) {
        if (cancelled) {
            return State.CANCELLED;
        }
        return isCompleted() ? State.COMPLETED : workerState.get();
    }
}
