package demo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanaryTest {
    @TempDir
    Path tempDir;

    @Test
    void reportsStableRollingWithNoCanaryWhenFileDoesNotExist() {
        Map<String, Object> status = Canary.status(tempDir.resolve("status.properties"));
        assertEquals("stable", status.get("state"));
        assertEquals("rolling", status.get("strategy"));
        assertEquals(false, status.get("canary_active"));
        assertEquals(HostInfo.getVersion(), status.get("stable_version"));
        assertNull(status.get("canary_version"));
        assertEquals("not_reported", status.get("verification"));
        assertTrue(status.get("message").toString().contains("No canary is in progress"));
        assertEquals(status.get("message"), status.get("detail"));
    }

    @Test
    void readsLivePipelinePropertiesOnEverySnapshot() throws Exception {
        Path statusFile = tempDir.resolve("status.properties");
        Files.writeString(statusFile, """
            state=progressing
            strategy=canary
            stableVersion=2.4.6
            canaryVersion=2.5.0
            traffic=10% canary / 90% stable
            verification=RUNNING
            message=Waiting for the canary verification step
            """);

        Map<String, Object> active = Canary.status(statusFile);
        assertEquals("progressing", active.get("state"));
        assertEquals("canary", active.get("strategy"));
        assertEquals(true, active.get("canary_active"));
        assertEquals("2.4.6", active.get("stable_version"));
        assertEquals("2.5.0", active.get("canary_version"));
        assertEquals("10% canary / 90% stable", active.get("traffic"));
        assertEquals("RUNNING", active.get("verification"));
        assertEquals("Waiting for the canary verification step", active.get("message"));
        assertEquals(active.get("message"), active.get("detail"));

        Files.writeString(statusFile, """
            state=stable
            strategy=canary
            stableVersion=2.5.0
            canaryVersion=2.5.0
            traffic=100% stable
            verification=SUCCEEDED
            message=Canary promoted to stable
            """);
        Map<String, Object> promoted = Canary.status(statusFile);
        assertEquals("stable", promoted.get("state"));
        assertEquals(false, promoted.get("canary_active"));
        assertEquals("2.5.0", promoted.get("stable_version"));
        assertEquals("SUCCEEDED", promoted.get("verification"));
        assertEquals("Canary promoted to stable", promoted.get("message"));

        Files.delete(statusFile);
        Map<String, Object> removed = Canary.status(statusFile);
        assertEquals("stable", removed.get("state"));
        assertEquals("rolling", removed.get("strategy"));
        assertNull(removed.get("canary_version"));
    }

    @Test
    void failedStateIsNotActiveAndBlankOptionalValuesStayUnknown() throws Exception {
        Path statusFile = tempDir.resolve("status.properties");
        Files.writeString(statusFile, """
            state=failed
            stableVersion=2.4.6
            canaryVersion=
            verification=FAILED
            traffic=Canary paused
            message=Verification failed
            """);
        Map<String, Object> status = Canary.status(statusFile);
        assertEquals(false, status.get("canary_active"));
        assertEquals("rolled_back", status.get("phase"));
        assertNull(status.get("canary_version"));
        assertEquals("FAILED", status.get("verification"));
    }

    @Test
    void everyStateThePipelineWritesWhileACanaryPodExistsIsActive() throws Exception {
        Path statusFile = tempDir.resolve("status.properties");
        Map<String, String> phases = Map.of(
            "canary", "starting",
            "verifying", "verifying",
            "promoting", "promoting");
        for (var entry : phases.entrySet()) {
            Files.writeString(statusFile, "state=" + entry.getKey() + "\nstrategy=canary\n");
            Map<String, Object> status = Canary.status(statusFile);
            assertEquals(true, status.get("canary_active"), entry.getKey() + " should be active");
            assertEquals(entry.getValue(), status.get("phase"), entry.getKey());
        }
        Files.writeString(statusFile, "state=stable\nstrategy=canary\n");
        assertEquals("stable", Canary.status(statusFile).get("phase"));
        assertEquals("stable", Canary.status(tempDir.resolve("missing.properties")).get("phase"));
    }

    @Test
    void doesNotSimulateTraffic() {
        Map<String, Object> status = Canary.status(tempDir.resolve("missing.properties"));
        assertEquals(false, status.get("traffic_measured"));
        for (String key : status.keySet()) {
            assertFalse(key.contains("request") || key.contains("percent") || key.contains("error_rate")
                || key.contains("latency"), () -> "unexpected traffic metric: " + key);
        }
    }
}
