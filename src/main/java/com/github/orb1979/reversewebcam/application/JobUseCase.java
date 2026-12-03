package com.github.orb1979.reversewebcam.application;

import java.io.IOException;
import java.util.List;

public interface JobUseCase {

    /** Active Jobs only. */
    List<JobDto> list();

    void stop(String videoId) throws IOException;
}
