package demo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
    void mapsServicePort80ToNginxContainerPort8080() {
        String values = chartFile("values.yaml");
        String doomValues = values.substring(values.indexOf("\ndoom:"));
        String deployment = chartFile("templates/doom-deployment.yaml");
        String service = chartFile("templates/doom-service.yaml");
        assertTrue(doomValues.contains("port: 80\n    targetPort: 8080"));
        assertTrue(deployment.contains("containerPort: {{ .Values.doom.service.targetPort }}"));
        assertTrue(service.contains("port: {{ .Values.doom.service.port }}"));
        assertTrue(service.contains("targetPort: {{ .Values.doom.service.targetPort }}"));
    }

    @Test
    void deploysCompanionDoomImageAndEnvironmentSafeClusterIpService() {
        String values = chartFile("values.yaml");
        String doomValues = values.substring(values.indexOf("\ndoom:"));
        String deployment = chartFile("templates/doom-deployment.yaml");
        String service = chartFile("templates/doom-service.yaml");
        assertTrue(doomValues.contains("repository: scdemo.harness.io/oci/docker/harness-doom"));
        assertTrue(doomValues.contains("tag: latest"));
        assertTrue(doomValues.contains("type: ClusterIP"));
        assertFalse(doomValues.contains("nodePort:"));
        assertTrue(deployment.contains("image: \"{{ .Values.doom.image.repository }}:{{ .Values.doom.image.tag }}\""));
        assertTrue(deployment.contains("name: demo-app-doom"));
        assertTrue(service.contains("type: {{ .Values.doom.service.type }}"));
        assertFalse(service.contains("nodePort:"));
        assertTrue(service.contains("app: demo-app-doom"));
    }
}
