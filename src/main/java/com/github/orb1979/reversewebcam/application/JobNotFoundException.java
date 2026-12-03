package com.github.orb1979.reversewebcam.application;

public class JobNotFoundException extends RuntimeException {

    JobNotFoundException(String videoId) {
        super("No active Job for Video " + videoId);
    }
}
