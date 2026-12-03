package com.github.orb1979.reversewebcam.domain;

import java.util.List;

/** Runs the Workers, one per Reversal. */
public interface VideoReverser {

    void start(String videoId);

    /** What the Worker alone says: PENDING, STARTED or FAILED. */
    State workerState(String videoId);

    /** Jobs of Workers that have not finished. */
    List<ActiveJob> listRunning();

    /** Removes the Job and its Worker. */
    void stop(String videoId);
}
