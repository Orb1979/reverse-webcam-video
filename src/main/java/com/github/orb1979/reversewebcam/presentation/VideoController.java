package com.github.orb1979.reversewebcam.presentation;

import com.github.orb1979.reversewebcam.application.VideoDto;
import com.github.orb1979.reversewebcam.application.VideoUseCase;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/videos")
class VideoController {

    private final VideoUseCase videos;

    VideoController(VideoUseCase videos) {
        this.videos = videos;
    }

    @GetMapping("/{id}")
    VideoDto get(@PathVariable String id) {
        return videos.get(id);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<VideoDto> submit(@RequestPart("file") MultipartFile file) throws IOException {
        requireVideoFile(file);
        try (InputStream take = file.getInputStream()) {
            VideoDto video = videos.submit(take);
            return ResponseEntity.created(URI.create("/api/videos/" + video.id())).body(video);
        }
    }

    private static void requireVideoFile(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("video/")) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "The Take is not a video");
        }
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The Take is empty");
        }
    }
}
