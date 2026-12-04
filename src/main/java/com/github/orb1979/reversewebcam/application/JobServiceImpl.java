package com.github.orb1979.reversewebcam.application;

import com.github.orb1979.reversewebcam.domain.ActiveJob;
import com.github.orb1979.reversewebcam.domain.State;
import com.github.orb1979.reversewebcam.domain.Video;
import com.github.orb1979.reversewebcam.domain.VideoRepository;
import com.github.orb1979.reversewebcam.domain.VideoReverser;
import java.io.IOException;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
class JobServiceImpl implements JobService {

    private final VideoRepository videoRepository;
    private final VideoReverser videoReverser;

    JobServiceImpl(VideoRepository videoRepository, VideoReverser videoReverser) {
        this.videoRepository = videoRepository;
        this.videoReverser = videoReverser;
    }

    @Override
    public List<JobDto> list() {
        return videoReverser.listRunning().stream()
                .filter(this::isActive)
                .map(job -> new JobDto(job.videoId(), job.state(), job.startedAt()))
                .toList();
    }

    @Override
    public void stop(String videoId) throws IOException {
        if (videoReverser.listRunning().stream().noneMatch(job -> job.videoId().equals(videoId) && isStoppable(job))) {
            throw new JobNotFoundException(videoId);
        }
        // Marked first, so the Video never looks unfinished or FAILED while its Job is being removed.
        videoRepository.markCancelled(videoId);
        videoReverser.stop(videoId);
    }

    /** A marked Video whose Job still runs means an earlier Stop failed halfway, so it may be retried. */
    private boolean isStoppable(ActiveJob job) {
        return isActive(job) || videoRepository.findById(job.videoId()).filter(Video::cancelled).isPresent();
    }

    /** The Video's files can settle its State before Kubernetes reports the Job as finished. */
    private boolean isActive(ActiveJob job) {
        return videoRepository.findById(job.videoId())
                .map(video -> video.state(job::state))
                .filter(State::isActive)
                .isPresent();
    }
}
