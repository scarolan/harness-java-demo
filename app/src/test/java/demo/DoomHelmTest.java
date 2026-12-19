package demo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DoomHelmTest {
    private static String chartFile(String relativePath) {
        try {
            return Files.readString(Path.of("helm", "demo-app").resolve(relativePath));
        } catch (IOException e) {
            throw new IllegalStateException("Could not read Helm chart file " + relativePath, e);
        }
    }

    @Test
    void passesDefaultDoomUrlToJavaApp() {
        String values = chartFile("values.yaml");
        String deployment = chartFile("templates/deployment.yaml");
        assertTrue(values.contains("DOOM_URL: \"http://localhost:30666\""));
        assertTrue(deployment.contains("- name: DOOM_URL"));
        assertTrue(deployment.contains("value: {{ .Values.env.DOOM_URL | quote }}"));
    }

    @Test
    void deploysCompanionDoomImageAndNodePortService() {
        String values = chartFile("values.yaml");
        String deployment = chartFile("templates/doom-deployment.yaml");
        String service = chartFile("templates/doom-service.yaml");
        assertTrue(values.contains("repository: scdemo.harness.io/oci/docker/harness-doom"));
        assertTrue(values.contains("tag: latest"));
        assertTrue(values.contains("type: NodePort"));
        assertTrue(values.contains("nodePort: 30666"));
        assertTrue(deployment.contains("image: \"{{ .Values.doom.image.repository }}:{{ .Values.doom.image.tag }}\""));
        assertTrue(deployment.contains("name: demo-app-doom"));
        assertTrue(service.contains("nodePort: {{ .Values.doom.service.nodePort }}"));
        assertTrue(service.contains("app: demo-app-doom"));
    }
}
