package com.github.orb1979.reversewebcam.infrastructure;

import com.github.orb1979.reversewebcam.domain.State;
import com.github.orb1979.reversewebcam.domain.Video;
import com.github.orb1979.reversewebcam.domain.VideoRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Repository;
import org.springframework.util.FileSystemUtils;

/** One folder per Video id under the data directory. */
@Repository
class VideoRepositoryImpl implements VideoRepository {

    private static final String ORIGINAL = "original";

    private static final Pattern ID = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");

    private final Path dataDir;

    VideoRepositoryImpl(ReverseProperties properties) {
        this.dataDir = properties.dataDir();
    }

    @Override
    public Video create(InputStream take) throws IOException {
        String id = UUID.randomUUID().toString();
        Path folder = Files.createDirectories(dataDir.resolve(id));
        Files.copy(take, folder.resolve(ORIGINAL));
        return new Video(id, State.PENDING);
    }

    @Override
    public Optional<Video> findById(String id) {
        // Only ids this repository issued may be resolved to a path.
        if (!ID.matcher(id).matches() || !Files.isRegularFile(dataDir.resolve(id).resolve(ORIGINAL))) {
            return Optional.empty();
        }
        return Optional.of(new Video(id, State.PENDING));
    }

    @Override
    public void delete(String id) throws IOException {
        FileSystemUtils.deleteRecursively(dataDir.resolve(id));
    }
}
