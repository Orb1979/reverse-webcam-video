package com.github.orb1979.reversewebcam.application;

import com.github.orb1979.reversewebcam.domain.State;
import com.github.orb1979.reversewebcam.domain.Video;
import com.github.orb1979.reversewebcam.domain.VideoRepository;
import com.github.orb1979.reversewebcam.domain.VideoReverser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
class VideoServiceImpl implements VideoService {

    private final VideoRepository videoRepository;
    private final VideoReverser videoReverser;

    VideoServiceImpl(VideoRepository videoRepository, VideoReverser videoReverser) {
        this.videoRepository = videoRepository;
        this.videoReverser = videoReverser;
    }

    @Override
    public VideoDto submit(InputStream take) throws IOException {
        Video video = videoRepository.create(take);
        startReversal(video.id());
        return toDto(video);
    }

    @Override
    public VideoDto get(String id) {
        return toDto(find(id));
    }

    @Override
    public List<VideoDto> list() throws IOException {
        return videoRepository.findAll().stream().map(this::toDto).toList();
    }

    @Override
    public List<VideoDto> list(State state) throws IOException {
        return list().stream().filter(video -> video.state() == state).toList();
    }

    @Override
    public Path reversedVideo(String id) {
        Video video = find(id);
        if (!video.isCompleted()) {
            throw new VideoNotCompletedException(id);
        }
        return videoRepository.reversedVideo(id);
    }

    private Video find(String id) {
        return videoRepository.findById(id).orElseThrow(() -> new VideoNotFoundException(id));
    }

    /** A Video without a Worker would stay PENDING forever, so we delete it  */
    private void startReversal(String id) throws IOException {
        try {
            videoReverser.start(id);
        } catch (RuntimeException e) {
            videoRepository.delete(id);
            throw e;
        }
    }

    private VideoDto toDto(Video video) {
        State state = video.state(() -> videoReverser.workerState(video.id()));
        String reversedUrl = state == State.COMPLETED ? "/api/videos/" + video.id() + "/reversed" : null;
        return new VideoDto(video.id(), state, reversedUrl);
    }
}
