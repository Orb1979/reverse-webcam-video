package com.github.orb1979.reversewebcam;

import io.fabric8.kubernetes.client.ConfigBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import io.fabric8.kubernetes.client.server.mock.KubernetesCrudDispatcher;
import io.fabric8.kubernetes.client.server.mock.KubernetesMockServer;
import io.fabric8.mockwebserver.Context;
import io.fabric8.mockwebserver.MockWebServer;
import java.util.HashMap;

/** The Kubernetes boundary: Fabric8's mock API server in CRUD mode. */
final class MockCluster {

    private MockCluster() {
    }

    static KubernetesClient client() {
        var server = new KubernetesMockServer(
                new Context(), new MockWebServer(), new HashMap<>(), new KubernetesCrudDispatcher(), false);
        server.init();
        // Like a kubeconfig context that names no namespace, as Rancher Desktop's does.
        var config = new ConfigBuilder(server.createClient().getConfiguration()).withNamespace(null).build();
        return new KubernetesClientBuilder().withConfig(config).build();
    }
}
