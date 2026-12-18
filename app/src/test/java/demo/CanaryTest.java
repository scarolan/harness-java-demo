package demo;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class CanaryTest {
    @Test
    void reportsStableRollingWithNoCanary() {
        Map<String, Object> status = Canary.status();
        assertEquals("stable", status.get("state"));
        assertEquals("rolling", status.get("strategy"));
        assertEquals(false, status.get("canary_active"));
        assertEquals(HostInfo.getVersion(), status.get("stable_version"));
        assertNull(status.get("canary_version"));
    }

    @Test
    void doesNotSimulateTraffic() {
        Map<String, Object> status = Canary.status();
        assertEquals(false, status.get("traffic_measured"));
        for (String key : status.keySet()) {
            assertFalse(key.contains("request") || key.contains("percent") || key.contains("error_rate")
                || key.contains("latency"), () -> "unexpected traffic metric: " + key);
        }
    }

    @Test
    void isStableAcrossCalls() {
        assertEquals(Canary.status(), Canary.status());
    }
}
