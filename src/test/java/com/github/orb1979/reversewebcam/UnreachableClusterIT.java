package com.github.orb1979.reversewebcam;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import io.fabric8.kubernetes.client.Config;
import io.fabric8.kubernetes.client.ConfigBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import java.net.ConnectException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class UnreachableClusterIT {

    @TempDir
    static Path dataDir;

    @TestBean
    KubernetesClient kubernetesClient;

    @Autowired
    MockMvc mockMvc;

    static KubernetesClient kubernetesClient() {
        var config = new ConfigBuilder(Config.empty())
                .withMasterUrl("http://localhost:1")
                .withRequestRetryBackoffLimit(0)
                .build();
        return new KubernetesClientBuilder().withConfig(config).build();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("reverse.data-dir", dataDir::toString);
    }

    @Test
    void shouldKeepNoVideo_whenTheWorkerCannotBeStarted() throws Exception {
        var take = new MockMultipartFile("file", "take.webm", "video/webm", "take".getBytes());

        // MockMvc rethrows what a real server would answer with a 500.
        assertThatThrownBy(() -> mockMvc.perform(multipart("/api/videos").file(take)))
                .hasRootCauseInstanceOf(ConnectException.class);

        assertThat(dataDir).isEmptyDirectory();
    }
}
