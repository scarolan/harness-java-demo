package demo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ObservabilityHelmTest {
    private static String chartFile(String relativePath) {
        try {
            return Files.readString(Path.of("helm", "demo-app").resolve(relativePath));
        } catch (IOException e) {
            throw new IllegalStateException("Could not read Helm chart file " + relativePath, e);
        }
    }

    @Test
    void exposesPrometheusMetricsOnTheApplicationPort() {
        String values = chartFile("values.yaml");
        String deployment = chartFile("templates/deployment.yaml");
        assertTrue(deployment.contains("prometheus.io/scrape: \"true\""));
        assertTrue(deployment.contains("prometheus.io/path: \"/metrics\""));
        assertTrue(deployment.contains("prometheus.io/port: {{ .Values.service.targetPort | quote }}"));
        assertTrue(values.contains("targetPort: 8080"));
    }

    @Test
    void mountsTheOptionalLiveCanaryConfigMapWithoutRestartingTheApp() {
        String values = chartFile("values.yaml");
        String deployment = chartFile("templates/deployment.yaml");
        assertTrue(values.contains("configMapName: \"demo-app-canary\""));
        assertTrue(deployment.contains("mountPath: /etc/demo/canary"));
        assertTrue(deployment.contains("readOnly: true"));
        assertTrue(deployment.contains("name: canary-status"));
        assertTrue(deployment.contains("name: {{ .Values.canary.configMapName }}"));
        assertTrue(deployment.contains("optional: true"));
    }
}
