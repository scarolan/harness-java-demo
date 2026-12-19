package demo;

import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exercises environment-dependent entry points in isolated JVMs. */
class AppProcessTest {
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

    private static String runProbe(String probe, String name, String value) throws Exception {
        ProcessBuilder builder = javaProcess("demo.AppProcessTest$" + probe);
        if (value == null) {
            builder.environment().remove(name);
        } else {
            builder.environment().put(name, value);
        }
        Process process = builder.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        assertTrue(process.waitFor(30, TimeUnit.SECONDS), probe + " did not finish");
        assertEquals(0, process.exitValue(), output);
        return output;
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

    public static class PortProbe {
        public static void main(String[] args) {
            System.out.println(App.getPort());
        }
    }

    public static class VersionProbe {
        public static void main(String[] args) {
            System.out.println(HostInfo.getVersion());
        }
    }
}
