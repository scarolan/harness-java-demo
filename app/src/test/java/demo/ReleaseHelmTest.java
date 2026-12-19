package demo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ReleaseHelmTest {
    private static final Map<String, String> RELEASE_ENV = Map.ofEntries(
        Map.entry("APP_ENVIRONMENT", "environment"),
        Map.entry("IMAGE", "image"),
        Map.entry("IMAGE_DIGEST", "digest"),
        Map.entry("GIT_COMMIT", "commit"),
        Map.entry("BUILT_BY", "builtBy"),
        Map.entry("SIGNATURE_VERIFICATION", "signatureVerification"),
        Map.entry("PROVENANCE_VERIFICATION", "provenanceVerification"),
        Map.entry("APPROVED_BY", "approvedBy"),
        Map.entry("PIPELINE_RUN_ID", "pipelineRunId"),
        Map.entry("PIPELINE_RUN_URL", "pipelineRunUrl"),
        Map.entry("SBOM_NAME", "sbomName"),
        Map.entry("AI_VERDICT", "aiVerdict"),
        Map.entry("AI_FINDINGS_COUNT", "aiFindingsCount"));

    private static String chartFile(String relativePath) {
        try {
            return Files.readString(Path.of("helm", "demo-app").resolve(relativePath));
        } catch (IOException e) {
            throw new IllegalStateException("Could not read Helm chart file " + relativePath, e);
        }
    }

    @Test
    void passesEveryReleaseValueToTheAppAsAnEnvironmentVariable() {
        String values = chartFile("values.yaml");
        String deployment = chartFile("templates/deployment.yaml");
        assertTrue(values.contains("\nrelease:\n"));
        RELEASE_ENV.forEach((envName, key) -> {
            assertTrue(values.contains("\n  " + key + ": \"\""), () -> "values.yaml default for release." + key);
            assertTrue(deployment.contains("- name: " + envName + "\n              value: {{ .Values.release."
                + key + " | default \"\" | quote }}"), () -> "deployment env " + envName);
        });
    }

    @Test
    void pullsTheVerifiedDigestWhenOneIsSupplied() {
        String values = chartFile("values.yaml");
        String deployment = chartFile("templates/deployment.yaml");
        assertTrue(values.contains("  tag: latest\n  # When set, pods pull repository@digest"));
        assertTrue(values.contains("  digest: \"\"\n  pullPolicy: IfNotPresent"));
        assertTrue(deployment.contains("image: \"{{ .Values.image.repository }}{{ if .Values.image.digest }}@"
            + "{{ .Values.image.digest }}{{ else }}:{{ .Values.image.tag }}{{ end }}\""));
    }
}
