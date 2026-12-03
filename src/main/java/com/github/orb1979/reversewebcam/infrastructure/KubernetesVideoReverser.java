package com.github.orb1979.reversewebcam.infrastructure;

import com.github.orb1979.reversewebcam.domain.State;
import com.github.orb1979.reversewebcam.domain.VideoReverser;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import io.fabric8.kubernetes.api.model.batch.v1.JobBuilder;
import io.fabric8.kubernetes.api.model.batch.v1.JobStatus;
import io.fabric8.kubernetes.client.KubernetesClient;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Component;

/** Follows the Kubernetes Job contract in README.md. */
@Component
class KubernetesVideoReverser implements VideoReverser {

    private static final Map<String, String> LABELS = Map.of("app", "reverse-worker");
    private static final String DATA_VOLUME = "data";

    private final KubernetesClient client;
    private final ReverseProperties properties;

    KubernetesVideoReverser(KubernetesClient client, ReverseProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public void start(String videoId) {
        client.batch().v1().jobs().inNamespace(namespace()).resource(workerJob(videoId)).create();
    }

    @Override
    public State workerState(String videoId) {
        Job job = client.batch().v1().jobs().inNamespace(namespace()).withName(jobName(videoId)).get();
        if (job == null || job.getStatus() == null) {
            return State.PENDING;
        }
        if (hasFailed(job.getStatus())) {
            return State.FAILED;
        }
        Integer active = job.getStatus().getActive();
        return active != null && active > 0 ? State.STARTED : State.PENDING;
    }

    private static boolean hasFailed(JobStatus status) {
        return status.getConditions().stream()
                .anyMatch(condition -> "Failed".equals(condition.getType()) && "True".equals(condition.getStatus()));
    }

    private static String jobName(String videoId) {
        return "reverse-" + videoId;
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
