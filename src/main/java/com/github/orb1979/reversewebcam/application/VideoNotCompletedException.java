package com.github.orb1979.reversewebcam.application;

public class VideoNotCompletedException extends RuntimeException {

    VideoNotCompletedException(String id) {
        super("The Reversed Video of " + id + " is not ready: the Video is not COMPLETED");
    }
}
