package com.github.orb1979.reversewebcam.application;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.github.orb1979.reversewebcam.domain.State;

public record VideoDto(String id, State state, @JsonInclude(JsonInclude.Include.NON_NULL) String reversedUrl) {
}
