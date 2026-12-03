package com.github.orb1979.reversewebcam.application;

public class VideoNotFoundException extends RuntimeException {

    VideoNotFoundException(String id) {
        super("No Video with id " + id);
    }
}
