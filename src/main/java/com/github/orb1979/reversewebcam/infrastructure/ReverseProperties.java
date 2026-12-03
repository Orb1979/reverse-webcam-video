package com.github.orb1979.reversewebcam.infrastructure;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("reverse")
record ReverseProperties(Path dataDir, String workerImage) {

    ReverseProperties {
        // A hostPath volume needs an absolute path.
        dataDir = dataDir.toAbsolutePath().normalize();
    }
}
