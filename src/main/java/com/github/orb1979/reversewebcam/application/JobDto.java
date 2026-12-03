package com.github.orb1979.reversewebcam.application;

import com.github.orb1979.reversewebcam.domain.State;
import java.time.Instant;

public record JobDto(String videoId, State state, Instant startedAt) {
}
