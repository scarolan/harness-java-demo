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
    void keepsDoomSeparateSoTheAppChartHasOneWorkload() {
        String values = chartFile("values.yaml");
        Path templates = Path.of("helm", "demo-app", "templates");
        assertTrue(Files.exists(templates.resolve("deployment.yaml")));
        assertFalse(Files.exists(templates.resolve("doom-deployment.yaml")));
        assertFalse(Files.exists(templates.resolve("doom-service.yaml")));
        assertFalse(values.contains("\ndoom:"));
    }
}
