package com.github.orb1979.reversewebcam.domain;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

public interface VideoRepository {

    Video create(InputStream take) throws IOException;

    Optional<Video> findById(String id);

    void delete(String id) throws IOException;
}
