package com.github.orb1979.reversewebcam.presentation;

import com.github.orb1979.reversewebcam.application.JobDto;
import com.github.orb1979.reversewebcam.application.JobUseCase;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
class JobController {

    private final JobUseCase jobs;

    JobController(JobUseCase jobs) {
        this.jobs = jobs;
    }

    @GetMapping
    List<JobDto> list() {
        return jobs.list();
    }

    @DeleteMapping("/{videoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void stop(@PathVariable String videoId) throws IOException {
        jobs.stop(videoId);
    }
}
