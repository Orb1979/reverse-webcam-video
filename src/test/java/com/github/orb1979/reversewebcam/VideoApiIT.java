package com.github.orb1979.reversewebcam;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import io.fabric8.kubernetes.api.model.batch.v1.JobBuilder;
import io.fabric8.kubernetes.api.model.batch.v1.JobList;
import io.fabric8.kubernetes.api.model.batch.v1.JobStatus;
import io.fabric8.kubernetes.api.model.batch.v1.JobStatusBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.NonNamespaceOperation;
import io.fabric8.kubernetes.client.dsl.ScalableResource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.util.FileSystemUtils;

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
    void shouldBePending_whenTheWorkerIsNotYetRunning() throws Exception {
        String id = submitTake();

        expectState(id, "PENDING").andExpect(jsonPath("$.reversedUrl").doesNotExist());
    }

    @Test
    void shouldBeStarted_whenTheJobIsActive() throws Exception {
        String id = submitTake();

        reportStatus(id, new JobStatusBuilder().withActive(1).build());

        expectState(id, "STARTED").andExpect(jsonPath("$.reversedUrl").doesNotExist());
    }

    @Test
    void shouldBeFailed_whenTheJobFailed() throws Exception {
        String id = submitTake();

        reportStatus(id, new JobStatusBuilder()
                .withFailed(1)
                .addNewCondition().withType("Failed").withStatus("True").endCondition()
                .build());

        expectState(id, "FAILED").andExpect(jsonPath("$.reversedUrl").doesNotExist());
    }

    @Test
    void shouldBeCompletedWithLink_whenTheReversedVideoExists() throws Exception {
        String id = submitTake();

        completeReversal(id);
        reportStatus(id, new JobStatusBuilder().withSucceeded(1).build());

        expectState(id, "COMPLETED")
                .andExpect(jsonPath("$.reversedUrl").value("/api/videos/" + id + "/reversed"));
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

    @Test
    void shouldStreamTheReversedVideo_whenCompleted() throws Exception {
        String id = submitTake();
        completeReversal(id);

        mockMvc.perform(get("/api/videos/{id}/reversed", id))
                .andExpect(status().isOk())
                .andExpect(content().contentType("video/webm"))
                .andExpect(content().string("reversed"));
    }

    @Test
    void shouldRefuseTheReversedVideo_whenNotCompleted() throws Exception {
        String id = submitTake();

        mockMvc.perform(get("/api/videos/{id}/reversed", id))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void shouldReturnNotFound_whenStreamingAnUnknownVideo() throws Exception {
        mockMvc.perform(get("/api/videos/{id}/reversed", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldListVideosNewestFirst() throws Exception {
        clearDataDir();
        String older = submitTake();
        String newer = submitTake();
        submittedAt(older, "2026-01-01T10:00:00Z");
        submittedAt(newer, "2026-01-01T11:00:00Z");
        // Finishing the older Reversal later must not move it up the list.
        completeReversal(older);

        mockMvc.perform(get("/api/videos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(contains(newer, older)))
                .andExpect(jsonPath("$[0].state").value("PENDING"))
                .andExpect(jsonPath("$[1].reversedUrl").value("/api/videos/" + older + "/reversed"));
    }

    @Test
    void shouldListOnlyMatchingVideos_whenFilteredByState() throws Exception {
        clearDataDir();
        submitTake();
        String completed = submitTake();
        completeReversal(completed);

        mockMvc.perform(get("/api/videos").param("state", "COMPLETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(contains(completed)));
    }

    @Test
    void shouldListNothing_whenThereAreNoVideos() throws Exception {
        clearDataDir();

        mockMvc.perform(get("/api/videos"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void shouldRejectTheFilter_whenTheStateIsUnknown() throws Exception {
        mockMvc.perform(get("/api/videos").param("state", "DONE"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void shouldListOnlyActiveJobs() throws Exception {
        clearJobsAndData();
        String pending = submitTake();
        String started = submitTake();
        reportStatus(started, new JobStatusBuilder().withActive(1).withStartTime("2026-01-01T10:00:00Z").build());
        reportStatus(submitTake(), new JobStatusBuilder()
                .withSucceeded(1)
                .addNewCondition().withType("Complete").withStatus("True").endCondition()
                .build());
        reportStatus(submitTake(), new JobStatusBuilder()
                .withFailed(1)
                .addNewCondition().withType("Failed").withStatus("True").endCondition()
                .build());
        completeReversal(submitTake());
        removeAppLabel(submitTake());

        mockMvc.perform(get("/api/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].videoId").value(containsInAnyOrder(pending, started)))
                .andExpect(jsonPath("$[?(@.videoId=='" + pending + "')].state").value("PENDING"))
                .andExpect(jsonPath("$[?(@.videoId=='" + started + "')].state").value("STARTED"))
                .andExpect(jsonPath("$[?(@.videoId=='" + started + "')].startedAt").value("2026-01-01T10:00:00Z"));
    }

    @Test
    void shouldListNoJobs_whenNoneAreActive() throws Exception {
        clearJobsAndData();

        mockMvc.perform(get("/api/jobs"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void shouldCancelTheVideoForGood_whenItsJobIsStopped() throws Exception {
        clearJobsAndData();
        String id = submitTake();
        reportStatus(id, new JobStatusBuilder().withActive(1).build());

        mockMvc.perform(delete("/api/jobs/{videoId}", id)).andExpect(status().isNoContent());

        assertThat(dataDir.resolve(id).resolve("CANCELLED")).exists();
        assertThat(jobs().withName("reverse-" + id).get()).isNull();
        expectState(id, "CANCELLED").andExpect(jsonPath("$.reversedUrl").doesNotExist());
        mockMvc.perform(get("/api/jobs")).andExpect(content().json("[]"));
        // A Worker that was still finishing must not revive the Video.
        completeReversal(id);
        expectState(id, "CANCELLED").andExpect(jsonPath("$.reversedUrl").doesNotExist());
        mockMvc.perform(get("/api/videos/{id}/reversed", id)).andExpect(status().isConflict());
    }

    @Test
    void shouldStopTheJob_whenAnEarlierStopOnlyMarkedTheVideo() throws Exception {
        String id = submitTake();
        // What a Stop leaves behind when the cluster could not delete the Job.
        Files.createFile(dataDir.resolve(id).resolve("CANCELLED"));

        mockMvc.perform(delete("/api/jobs/{videoId}", id)).andExpect(status().isNoContent());

        assertThat(jobs().withName("reverse-" + id).get()).isNull();
    }

    @Test
    void shouldReturnNotFound_whenStoppingAFinishedJob() throws Exception {
        String id = submitTake();
        reportStatus(id, new JobStatusBuilder()
                .withSucceeded(1)
                .addNewCondition().withType("Complete").withStatus("True").endCondition()
                .build());
        completeReversal(id);

        mockMvc.perform(delete("/api/jobs/{videoId}", id))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(dataDir.resolve(id).resolve("CANCELLED")).doesNotExist();
        assertThat(jobs().withName("reverse-" + id).get()).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"00000000-0000-0000-0000-000000000000", "unknown"})
    void shouldReturnNotFound_whenStoppingAnUnknownJob(String id) throws Exception {
        mockMvc.perform(delete("/api/jobs/{videoId}", id))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    private NonNamespaceOperation<Job, JobList, ScalableResource<Job>> jobs() {
        return kubernetesClient.batch().v1().jobs().inNamespace("default");
    }

    private void removeAppLabel(String id) {
        jobs().withName("reverse-" + id).edit(job -> new JobBuilder(job)
                .editMetadata().removeFromLabels("app").endMetadata()
                .build());
    }

    private void clearJobsAndData() throws IOException {
        jobs().delete();
        clearDataDir();
    }

    private static void clearDataDir() throws IOException {
        try (var entries = Files.list(dataDir)) {
            for (Path entry : entries.toList()) {
                FileSystemUtils.deleteRecursively(entry);
            }
        }
    }

    private static void submittedAt(String id, String instant) throws IOException {
        Files.setLastModifiedTime(dataDir.resolve(id).resolve("original"), FileTime.from(Instant.parse(instant)));
    }

    private String submitTake() throws Exception {
        var take = new MockMultipartFile("file", "take.webm", "video/webm", "take".getBytes());
        var response = mockMvc.perform(multipart("/api/videos").file(take))
                .andExpect(status().isCreated())
                .andReturn().getResponse();
        return JsonPath.read(response.getContentAsString(), "$.id");
    }

    private ResultActions expectState(String id, String state) throws Exception {
        return mockMvc.perform(get("/api/videos/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.state").value(state));
    }

    private void reportStatus(String id, JobStatus jobStatus) {
        Job job = jobs().withName("reverse-" + id).get();
        job.setStatus(jobStatus);
        jobs().resource(job).updateStatus();
    }

    private static void completeReversal(String id) throws IOException {
        Files.writeString(dataDir.resolve(id).resolve("reversed.webm"), "reversed");
    }

    private void assertWorkerJob(String id) {
        Job job = jobs().withName("reverse-" + id).get();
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
