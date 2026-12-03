package com.github.orb1979.reversewebcam.application;

import java.io.IOException;
import java.io.InputStream;

public interface VideoUseCase {

    VideoDto submit(InputStream take) throws IOException;

    VideoDto get(String id);
}
