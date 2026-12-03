package com.github.orb1979.reversewebcam;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import io.fabric8.kubernetes.client.KubernetesClient;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "reverse.worker-image=test-worker:1")
@AutoConfigureMockMvc
class VideoApiIT {

    @TempDir
    static Path dataDir;

    @TestBean
    KubernetesClient kubernetesClient;

    @Autowired
    MockMvc mockMvc;

    static KubernetesClient kubernetesClient() {
        return MockCluster.client();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("reverse.data-dir", dataDir::toString);
    }

    @Test
    void shouldCreatePendingVideo_whenTakeIsSubmitted() throws Exception {
        var take = new MockMultipartFile("file", "take.webm", "video/webm;codecs=vp8,opus", "take".getBytes());

        var response = mockMvc.perform(multipart("/api/videos").file(take))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("PENDING"))
                .andReturn().getResponse();

        String id = JsonPath.read(response.getContentAsString(), "$.id");
        assertThat(response.getHeader("Location")).isEqualTo("/api/videos/" + id);
        assertThat(dataDir.resolve(id).resolve("original")).hasContent("take");
        assertWorkerJob(id);
    }

    @Test
    void shouldReturnState_whenVideoExists() throws Exception {
        var take = new MockMultipartFile("file", "take.webm", "video/webm", "take".getBytes());
        var response = mockMvc.perform(multipart("/api/videos").file(take)).andReturn().getResponse();
        String id = JsonPath.read(response.getContentAsString(), "$.id");

        mockMvc.perform(get("/api/videos/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.state").value("PENDING"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"00000000-0000-0000-0000-000000000000", "unknown", ".."})
    void shouldReturnNotFound_whenVideoIsUnknown(String id) throws Exception {
        mockMvc.perform(get("/api/videos/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @ParameterizedTest
    @CsvSource({
        "text/plain, hello, 415",
        "application/octet-stream, hello, 415",
        ", hello, 415",
        "video/webm, '', 400"
    })
    void shouldRejectSubmission_whenFileIsNotAVideo(String contentType, String body, int expected) throws Exception {
        var file = new MockMultipartFile("file", "take.webm", contentType, body.getBytes());

        mockMvc.perform(multipart("/api/videos").file(file))
                .andExpect(status().is(expected))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    private void assertWorkerJob(String id) {
        Job job = kubernetesClient.batch().v1().jobs().inNamespace("default").withName("reverse-" + id).get();
        assertThat(job.getMetadata().getLabels()).containsEntry("app", "reverse-worker");
        assertThat(job.getSpec().getBackoffLimit()).isZero();

        var template = job.getSpec().getTemplate();
        assertThat(template.getMetadata().getLabels()).containsEntry("app", "reverse-worker");
        assertThat(template.getSpec().getRestartPolicy()).isEqualTo("Never");
        assertThat(template.getSpec().getVolumes()).singleElement()
                .satisfies(volume -> assertThat(volume.getHostPath().getPath()).isEqualTo(dataDir.toString()));

        var container = template.getSpec().getContainers().getFirst();
        assertThat(container.getImage()).isEqualTo("test-worker:1");
        assertThat(container.getImagePullPolicy()).isEqualTo("Never");
        assertThat(container.getEnv()).singleElement()
                .satisfies(env -> assertThat(Map.entry(env.getName(), env.getValue()))
                        .isEqualTo(Map.entry("VIDEO_ID", id)));
        assertThat(container.getVolumeMounts()).singleElement()
                .satisfies(mount -> assertThat(mount.getMountPath()).isEqualTo("/data"));
    }
}
