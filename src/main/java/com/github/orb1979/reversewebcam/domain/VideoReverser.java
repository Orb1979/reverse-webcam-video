package com.github.orb1979.reversewebcam.domain;

/** Starts the Worker that performs one Reversal. */
public interface VideoReverser {

    void start(String videoId);

    /** What the Worker alone says: PENDING, STARTED or FAILED. */
    State workerState(String videoId);
}
