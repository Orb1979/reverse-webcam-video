package com.github.orb1979.reversewebcam;

import static org.assertj.core.api.Assertions.assertThat;

import io.fabric8.kubernetes.client.KubernetesClient;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;

/** Over real HTTP: MockMvc bypasses the servlet container's multipart limits. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UploadLimitIT {

    @TempDir
    static Path dataDir;

    @TestBean
    KubernetesClient kubernetesClient;

    @LocalServerPort
    int port;

    static KubernetesClient kubernetesClient() {
        return MockCluster.client();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("reverse.data-dir", dataDir::toString);
    }

    @Test
    void shouldRejectSubmission_whenTakeIsOver50Megabytes() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/videos"))
                .header("Content-Type", "multipart/form-data; boundary=take")
                .POST(HttpRequest.BodyPublishers.ofByteArray(multipartBody(50 * 1024 * 1024 + 1)))
                .build();

        try (var http = HttpClient.newHttpClient()) {
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());

            assertThat(response.statusCode()).isEqualTo(413);
            assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
            assertThat(response.body()).contains("50 MB");
        }
        assertThat(dataDir).isEmptyDirectory();
    }

    private static byte[] multipartBody(int size) throws IOException {
        var body = new ByteArrayOutputStream();
        body.write(("--take\r\nContent-Disposition: form-data; name=\"file\"; filename=\"take.webm\"\r\n"
                + "Content-Type: video/webm\r\n\r\n").getBytes());
        body.write(new byte[size]);
        body.write("\r\n--take--\r\n".getBytes());
        return body.toByteArray();
    }
}
