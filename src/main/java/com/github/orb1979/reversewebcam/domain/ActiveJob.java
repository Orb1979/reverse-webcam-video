package com.github.orb1979.reversewebcam.domain;

import java.time.Instant;

/** A Job: a Worker that is currently active, identified by its Video's id. */
public record ActiveJob(String videoId, State state, Instant startedAt) {
}
