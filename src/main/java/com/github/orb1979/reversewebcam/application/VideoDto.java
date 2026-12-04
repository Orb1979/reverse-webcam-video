package com.github.orb1979.reversewebcam.application;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.github.orb1979.reversewebcam.domain.State;

// With Include.NON_NULL, the k:v is left out entirely when its value is null.
public record VideoDto(String id, State state, @JsonInclude(JsonInclude.Include.NON_NULL) String reversedUrl) {
}
