package demo;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Release strategy status. The pipeline deploys with a rolling strategy, so there is no canary
 * and no traffic split to report. The app does not measure or simulate traffic.
 */
public class Canary {
    public static Map<String, Object> status() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("strategy", "rolling");
        status.put("state", "stable");
        status.put("canary_active", false);
        status.put("stable_version", HostInfo.getVersion());
        status.put("canary_version", null);
        status.put("traffic_measured", false);
        status.put("detail", "No canary is in progress. Deployments use a rolling update, "
            + "and this app does not measure or simulate traffic.");
        return status;
    }
}
