package demo;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObservabilityHelmTest {
    @Test
    void rendersPrometheusAnnotationsWithoutACanaryVolumeByDefault() throws Exception {
        String rendered = helmTemplate();
        assertTrue(rendered.contains("prometheus.io/scrape: \"true\""));
        assertTrue(rendered.contains("prometheus.io/path: \"/metrics\""));
        assertTrue(rendered.contains("prometheus.io/port: \"8080\""));
        assertFalse(rendered.contains("mountPath: /etc/demo/canary"));
        assertFalse(rendered.contains("name: canary-status"));
    }

    @Test
    void rendersOptionalCanaryConfigMapVolumeAndReadOnlyMount() throws Exception {
        String rendered = helmTemplate("--set", "canary.configMapName=demo-app-canary");
        assertTrue(rendered.contains("mountPath: /etc/demo/canary"));
        assertTrue(rendered.contains("readOnly: true"));
        assertTrue(rendered.contains("name: canary-status"));
        assertTrue(rendered.contains("configMap:\n            name: demo-app-canary\n            optional: true"));
    }

    private static String helmTemplate(String... arguments) throws Exception {
        List<String> command = new ArrayList<>();
        command.add("helm");
        command.add("template");
        command.add("demo-app");
        command.add("helm/demo-app");
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(process.waitFor(30, TimeUnit.SECONDS), "helm template did not finish");
        assertEquals(0, process.exitValue(), () -> "helm template failed:\n" + output);
        return output;
    }
}
