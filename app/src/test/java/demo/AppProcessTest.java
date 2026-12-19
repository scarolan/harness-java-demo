package demo;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** Exercises environment-dependent entry points in isolated JVMs. */
class AppProcessTest {
    private static final String RESULT_PREFIX = "APP_PROCESS_TEST_RESULT=";

    @Test
    void portParsingHandlesMissingBlankInvalidAndConfiguredValues() throws Exception {
        for (String fallback : new String[] {null, "", "   ", "not-a-number", "123abc"}) {
            assertEquals("8080", runProbe("PortProbe", "PORT", fallback), "PORT=" + fallback);
        }
        assertEquals("0", runProbe("PortProbe", "PORT", "0"));
        assertEquals("19090", runProbe("PortProbe", "PORT", "19090"));
    }

    @Test
    void versionUsesEnvironmentAndBlankFallsBackToDev() throws Exception {
        assertEquals("2.4.6", runProbe("VersionProbe", "APP_VERSION", "2.4.6"));
        assertEquals("dev", runProbe("VersionProbe", "APP_VERSION", ""));
        assertEquals("dev", runProbe("VersionProbe", "APP_VERSION", "   "));
        assertEquals("dev", runProbe("VersionProbe", "APP_VERSION", null));
    }

    @Test
    void mainStartsTheHttpApplication() throws Exception {
        ProcessBuilder builder = javaProcess("demo.App");
        builder.environment().put("PORT", "0");
        Process process = builder.start();
        try {
            String log = awaitLog(process, "Listening on http://localhost:");
            Matcher port = Pattern.compile("Listening on http://localhost:(\\d+)/").matcher(log);
            assertTrue(port.find(), () -> "No listening port in app log: " + log);
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port.group(1) + "/health"))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
            HttpResponse<String> response = HttpClient.newHttpClient().send(request,
                HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            assertTrue(response.body().contains("\"status\":\"healthy\""));
        } finally {
            process.destroy();
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    private static String runProbe(String probe, String name, String value) throws Exception {
        ProcessBuilder builder = javaProcess("demo.AppProcessTest$" + probe);
        if (value == null) {
            builder.environment().remove(name);
        } else {
            builder.environment().put(name, value);
        }
        Process process = builder.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(process.waitFor(30, TimeUnit.SECONDS), probe + " did not finish");
        assertEquals(0, process.exitValue(), output);
        List<String> results = output.lines()
            .map(String::trim)
            .filter(line -> line.startsWith(RESULT_PREFIX))
            .toList();
        assertEquals(1, results.size(),
            () -> "Expected exactly one application result in output:\n" + output);
        return results.get(0).substring(RESULT_PREFIX.length());
    }

    private static ProcessBuilder javaProcess(String mainClass) {
        List<String> command = new ArrayList<>();
        command.add(System.getProperty("java.home") + "/bin/java");
        ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
            .filter(arg -> arg.startsWith("-javaagent:"))
            .forEach(command::add);
        command.add("-cp");
        command.add(System.getProperty("java.class.path"));
        command.add(mainClass);
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.redirectErrorStream(true);
        return builder;
    }

    private static String awaitLog(Process process, String expected) throws IOException, InterruptedException {
        StringBuilder log = new StringBuilder();
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(),
            StandardCharsets.UTF_8));
        Instant deadline = Instant.now().plusSeconds(30);
        while (Instant.now().isBefore(deadline)) {
            while (reader.ready()) {
                String line = reader.readLine();
                if (line == null) {
                    break;
                }
                log.append(line).append('\n');
                if (log.toString().contains(expected)) {
                    return log.toString();
                }
            }
            if (!process.isAlive()) {
                fail("Application exited before startup: " + log);
            }
            Thread.sleep(100);
        }
        fail("Timed out waiting for application startup: " + log);
        return log.toString();
    }

    public static class PortProbe {
        public static void main(String[] args) {
            System.out.println(RESULT_PREFIX + App.getPort());
        }
    }

    public static class VersionProbe {
        public static void main(String[] args) {
            System.out.println(RESULT_PREFIX + HostInfo.getVersion());
        }
    }
}
