package demo;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/** Live release strategy status supplied by the deployment pipeline through a ConfigMap. */
public class Canary {
    private static final Path STATUS_FILE = Path.of("/etc/demo/canary/status.properties");
    private static final Set<String> ACTIVE_STATES = Set.of("active", "progressing", "in_progress", "verifying");
    private static final String STABLE_MESSAGE = "No canary is in progress. Deployments use a rolling update, "
        + "and this app does not measure or simulate canary traffic splits.";

    public static Map<String, Object> status() {
        return status(STATUS_FILE);
    }

    static Map<String, Object> status(Path statusFile) {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(statusFile, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (NoSuchFileException e) {
            return stableStatus();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read canary status from " + statusFile, e);
        }

        String state = value(properties, "state", "stable");
        boolean active = ACTIVE_STATES.contains(state.toLowerCase(Locale.ROOT));
        String message = value(properties, "message", "No canary message was supplied by the deployment pipeline.");

        Map<String, Object> status = new LinkedHashMap<>();
        status.put("strategy", value(properties, "strategy", "rolling"));
        status.put("state", state);
        status.put("canary_active", active);
        status.put("stable_version", value(properties, "stableVersion", HostInfo.getVersion()));
        status.put("canary_version", value(properties, "canaryVersion", null));
        status.put("traffic_measured", false);
        status.put("traffic", value(properties, "traffic", "No canary traffic description was supplied."));
        status.put("verification", value(properties, "verification", "not_reported"));
        status.put("message", message);
        status.put("detail", message);
        return status;
    }

    private static Map<String, Object> stableStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("strategy", "rolling");
        status.put("state", "stable");
        status.put("canary_active", false);
        status.put("stable_version", HostInfo.getVersion());
        status.put("canary_version", null);
        status.put("traffic_measured", false);
        status.put("traffic", "No canary traffic split is configured or measured.");
        status.put("verification", "not_reported");
        status.put("message", STABLE_MESSAGE);
        status.put("detail", STABLE_MESSAGE);
        return status;
    }

    private static String value(Properties properties, String key, String fallback) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }
}
