package demo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.concurrent.atomic.LongAdder;

/** In-process Prometheus metrics populated only by requests handled by this app. */
public class PrometheusMetrics {
    public static final String CONTENT_TYPE = "text/plain; version=0.0.4; charset=utf-8";

    private final ConcurrentMap<RequestKey, RequestMetrics> requests = new ConcurrentHashMap<>();

    public void record(String method, String path, int status, long durationNanos) {
        RequestKey key = new RequestKey(method, path, status);
        requests.computeIfAbsent(key, ignored -> new RequestMetrics())
            .record(status >= 400, durationNanos / 1_000_000_000.0);
    }

    public String scrape() {
        List<RequestKey> keys = new ArrayList<>(requests.keySet());
        keys.sort(Comparator.comparing(RequestKey::method)
            .thenComparing(RequestKey::path)
            .thenComparingInt(RequestKey::status));

        StringBuilder output = new StringBuilder();
        output.append("# HELP java_demo_up Whether the application is healthy (1 when this endpoint responds).\n")
            .append("# TYPE java_demo_up gauge\n")
            .append("java_demo_up 1\n")
            .append("# HELP java_demo_http_requests_total HTTP requests handled by this application.\n")
            .append("# TYPE java_demo_http_requests_total counter\n");
        for (RequestKey key : keys) {
            RequestMetrics metrics = requests.get(key);
            appendSample(output, "java_demo_http_requests_total", key, metrics.count.sum());
        }

        output.append("# HELP java_demo_http_request_errors_total HTTP requests resulting in a 4xx or 5xx response.\n")
            .append("# TYPE java_demo_http_request_errors_total counter\n");
        for (RequestKey key : keys) {
            RequestMetrics metrics = requests.get(key);
            if (metrics.errors.sum() > 0) {
                appendSample(output, "java_demo_http_request_errors_total", key, metrics.errors.sum());
            }
        }

        output.append("# HELP java_demo_http_request_duration_seconds HTTP request handling duration.\n")
            .append("# TYPE java_demo_http_request_duration_seconds summary\n");
        for (RequestKey key : keys) {
            RequestMetrics metrics = requests.get(key);
            appendSample(output, "java_demo_http_request_duration_seconds_sum", key,
                metrics.durationSeconds.sum());
            appendSample(output, "java_demo_http_request_duration_seconds_count", key, metrics.count.sum());
        }
        return output.toString();
    }

    private static void appendSample(StringBuilder output, String name, RequestKey key, double value) {
        output.append(name)
            .append("{method=\"").append(escapeLabel(key.method()))
            .append("\",path=\"").append(escapeLabel(key.path()))
            .append("\",status=\"").append(key.status()).append('"')
            .append("} ").append(value).append('\n');
    }

    private static String escapeLabel(String value) {
        return value.replace("\\", "\\\\").replace("\n", "\\n").replace("\"", "\\\"");
    }

    private record RequestKey(String method, String path, int status) {
    }

    private static class RequestMetrics {
        private final LongAdder count = new LongAdder();
        private final LongAdder errors = new LongAdder();
        private final DoubleAdder durationSeconds = new DoubleAdder();

        private void record(boolean error, double seconds) {
            count.increment();
            if (error) {
                errors.increment();
            }
            durationSeconds.add(seconds);
        }
    }
}
