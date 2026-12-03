package com.github.orb1979.reversewebcam.application;

import com.github.orb1979.reversewebcam.domain.State;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

public interface VideoUseCase {

    VideoDto submit(InputStream take) throws IOException;

    VideoDto get(String id);

    List<VideoDto> list() throws IOException;

    List<VideoDto> list(State state) throws IOException;

    Path reversedVideo(String id);
}
