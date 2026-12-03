package com.github.orb1979.reversewebcam.domain;

import java.util.function.Supplier;

public record Video(String id, boolean hasReversedVideo) {

    /** The Worker is consulted only while there is no Reversed Video, which settles the State for good. */
    public State state(Supplier<State> workerState) {
        return hasReversedVideo ? State.COMPLETED : workerState.get();
    }
}
