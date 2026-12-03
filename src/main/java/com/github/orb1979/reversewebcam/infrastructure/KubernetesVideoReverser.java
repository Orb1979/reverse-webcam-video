package com.github.orb1979.reversewebcam.infrastructure;

import com.github.orb1979.reversewebcam.domain.ActiveJob;
import com.github.orb1979.reversewebcam.domain.State;
import com.github.orb1979.reversewebcam.domain.VideoReverser;
import io.fabric8.kubernetes.api.model.DeletionPropagation;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import io.fabric8.kubernetes.api.model.batch.v1.JobBuilder;
import io.fabric8.kubernetes.api.model.batch.v1.JobList;
import io.fabric8.kubernetes.api.model.batch.v1.JobStatus;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.NonNamespaceOperation;
import io.fabric8.kubernetes.client.dsl.ScalableResource;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Component;

/** Follows the Kubernetes Job contract in README.md. */
@Component
class KubernetesVideoReverser implements VideoReverser {

    private static final Map<String, String> LABELS = Map.of("app", "reverse-worker");
    private static final String DATA_VOLUME = "data";
    private static final String JOB_PREFIX = "reverse-";

    private final KubernetesClient client;
    private final ReverseProperties properties;

    KubernetesVideoReverser(KubernetesClient client, ReverseProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public void start(String videoId) {
        jobs().resource(workerJob(videoId)).create();
    }

    @Override
    public State workerState(String videoId) {
        Job job = jobs().withName(jobName(videoId)).get();
        if (job == null) {
            return State.PENDING;
        }
        return hasCondition(job, "Failed") ? State.FAILED : unfinishedState(job);
    }

    @Override
    public List<ActiveJob> listRunning() {
        return jobs().withLabels(LABELS).list().getItems().stream()
                .filter(job -> !isFinished(job))
                .map(KubernetesVideoReverser::activeJob)
                .toList();
    }

    @Override
    public void stop(String videoId) {
        // Propagation makes the cluster remove the pods too, so no work keeps running.
        jobs().withName(jobName(videoId)).withPropagationPolicy(DeletionPropagation.BACKGROUND).delete();
    }

    private NonNamespaceOperation<Job, JobList, ScalableResource<Job>> jobs() {
        return client.batch().v1().jobs().inNamespace(namespace());
    }

    private static ActiveJob activeJob(Job job) {
        String videoId = job.getMetadata().getName().substring(JOB_PREFIX.length());
        return new ActiveJob(videoId, unfinishedState(job), startedAt(job));
    }

    private static State unfinishedState(Job job) {
        JobStatus status = job.getStatus();
        boolean running = status != null && status.getActive() != null && status.getActive() > 0;
        return running ? State.STARTED : State.PENDING;
    }

    /** Kubernetes sets the start time a moment after creation. */
    private static Instant startedAt(Job job) {
        JobStatus status = job.getStatus();
        String time = status != null && status.getStartTime() != null
                ? status.getStartTime()
                : job.getMetadata().getCreationTimestamp();
        return time == null ? null : Instant.parse(time);
    }

    private static boolean isFinished(Job job) {
        return hasCondition(job, "Complete") || hasCondition(job, "Failed");
    }

    private static boolean hasCondition(Job job, String type) {
        return job.getStatus() != null && job.getStatus().getConditions().stream()
                .anyMatch(condition -> type.equals(condition.getType()) && "True".equals(condition.getStatus()));
    }

    private static String jobName(String videoId) {
        return JOB_PREFIX + videoId;
    }

    /** A kubeconfig context need not name a namespace; kubectl then uses "default". */
    private String namespace() {
        return Objects.requireNonNullElse(client.getNamespace(), "default");
    }

    private Job workerJob(String videoId) {
        return new JobBuilder()
                .withNewMetadata()
                    .withName(jobName(videoId))
                    .withLabels(LABELS)
                .endMetadata()
                .withNewSpec()
                    .withBackoffLimit(0)
                    .withNewTemplate()
                        .withNewMetadata()
                            .withLabels(LABELS)
                        .endMetadata()
                        .withNewSpec()
                            .withRestartPolicy("Never")
                            .addNewContainer()
                                .withName("worker")
                                .withImage(properties.workerImage())
                                .withImagePullPolicy("Never")
                                .addNewEnv()
                                    .withName("VIDEO_ID")
                                    .withValue(videoId)
                                .endEnv()
                                .addNewVolumeMount()
                                    .withName(DATA_VOLUME)
                                    .withMountPath("/data")
                                .endVolumeMount()
                            .endContainer()
                            .addNewVolume()
                                .withName(DATA_VOLUME)
                                .withNewHostPath()
                                    .withPath(properties.dataDir().toString())
                                    .withType("Directory")
                                .endHostPath()
                            .endVolume()
                        .endSpec()
                    .endTemplate()
                .endSpec()
                .build();
    }
}
