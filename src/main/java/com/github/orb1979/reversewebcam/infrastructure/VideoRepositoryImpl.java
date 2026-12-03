package com.github.orb1979.reversewebcam.infrastructure;

import com.github.orb1979.reversewebcam.domain.Video;
import com.github.orb1979.reversewebcam.domain.VideoRepository;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.stereotype.Repository;
import org.springframework.util.FileSystemUtils;

/** One folder per Video id under the data directory. */
@Repository
class VideoRepositoryImpl implements VideoRepository {

    private static final String ORIGINAL = "original";
    private static final String REVERSED = "reversed.webm";
    private static final String CANCELLED = "CANCELLED";

    private static final Pattern ID = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");

    private final Path dataDir;

    VideoRepositoryImpl(ReverseProperties properties) {
        this.dataDir = properties.dataDir();
    }

    /**
     * Saves a submitted Take as a new Video, in its own folder named after a new id.
     * The returned Video has no Reversed Video yet;
     */
    @Override
    public Video create(InputStream take) throws IOException {
        String id = UUID.randomUUID().toString();
        Path folder = Files.createDirectories(dataDir.resolve(id));
        Files.copy(take, folder.resolve(ORIGINAL));
        return new Video(id, false, false);
    }

    @Override
    public Optional<Video> findById(String id) {
        return isVideo(id) ? Optional.of(video(id)) : Optional.empty();
    }

    @Override
    public List<Video> findAll() throws IOException {
        if (Files.notExists(dataDir)) {
            return List.of();
        }
        try (Stream<Path> folders = Files.list(dataDir)) {
            return folders.map(folder -> folder.getFileName().toString())
                    .filter(this::isVideo)
                    // The original is never rewritten, unlike the folder, which changes when the Reversal ends.
                    .sorted(Comparator.comparing(this::submittedAt).reversed())
                    .map(this::video)
                    .toList();
        }
    }

    @Override
    public Path reversedVideo(String id) {
        return dataDir.resolve(id).resolve(REVERSED);
    }

    @Override
    public void markCancelled(String id) throws IOException {
        Files.write(dataDir.resolve(id).resolve(CANCELLED), new byte[0]);
    }

    @Override
    public void delete(String id) throws IOException {
        FileSystemUtils.deleteRecursively(dataDir.resolve(id));
    }

    private boolean isVideo(String id) {
        // Only ids this repository issued may be resolved to a path.
        return ID.matcher(id).matches() && Files.isRegularFile(dataDir.resolve(id).resolve(ORIGINAL));
    }

    private Video video(String id) {
        return new Video(id,
                Files.isRegularFile(reversedVideo(id)),
                Files.exists(dataDir.resolve(id).resolve(CANCELLED)));
    }

    private FileTime submittedAt(String id) {
        try {
            return Files.getLastModifiedTime(dataDir.resolve(id).resolve(ORIGINAL));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
