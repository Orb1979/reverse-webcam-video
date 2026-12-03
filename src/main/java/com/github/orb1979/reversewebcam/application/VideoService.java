package com.github.orb1979.reversewebcam.application;

import com.github.orb1979.reversewebcam.domain.Video;
import com.github.orb1979.reversewebcam.domain.VideoRepository;
import com.github.orb1979.reversewebcam.domain.VideoReverser;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.stereotype.Service;

@Service
class VideoService implements VideoUseCase {

    private final VideoRepository videos;
    private final VideoReverser reverser;

    VideoService(VideoRepository videos, VideoReverser reverser) {
        this.videos = videos;
        this.reverser = reverser;
    }

    @Override
    public VideoDto submit(InputStream take) throws IOException {
        Video video = videos.create(take);
        startReversal(video.id());
        return toDto(video);
    }

    @Override
    public VideoDto get(String id) {
        return videos.findById(id)
                .map(VideoService::toDto)
                .orElseThrow(() -> new VideoNotFoundException(id));
    }

    /** A Video without a Worker would stay PENDING forever, so it is not kept. */
    private void startReversal(String id) throws IOException {
        try {
            reverser.start(id);
        } catch (RuntimeException e) {
            videos.delete(id);
            throw e;
        }
    }

    private static VideoDto toDto(Video video) {
        return new VideoDto(video.id(), video.state());
    }
}
