package com.github.orb1979.reversewebcam.domain;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** Note: there is no database, the file system is the storage **/
public interface VideoRepository {

    Video create(InputStream take) throws IOException;

    Optional<Video> findById(String id);

    /** Newest Submission first. */
    List<Video> findAll() throws IOException;

    /** Where the Video's Reversed Video is, once it has one. */
    Path reversedVideo(String id);

    /** Records that the Video was stopped, permanently. */
    void markCancelled(String id) throws IOException;

    void delete(String id) throws IOException;
}
