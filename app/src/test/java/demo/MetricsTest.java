package demo;

import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetricsTest {
    private Javalin app;
    private HttpClient client;
    private String baseUrl;

    @BeforeEach
    void setUp() {
        app = App.createApp().start(0);
        client = HttpClient.newHttpClient();
        baseUrl = "http://localhost:" + app.port();
    }

    @AfterEach
    void tearDown() {
        if (app != null) {
            app.stop();
        }
    }

    @Test
    void startsWithoutSyntheticHttpTraffic() throws Exception {
        HttpResponse<String> response = get("/metrics");
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("")
            .contains("text/plain; version=0.0.4"));
        assertTrue(response.body().contains("# TYPE java_demo_up gauge\njava_demo_up 1\n"));
        assertTrue(response.body().contains("# TYPE java_demo_http_requests_total counter\n"));
        assertTrue(response.body().contains("# TYPE java_demo_http_request_errors_total counter\n"));
        assertTrue(response.body().contains("# TYPE java_demo_http_request_duration_seconds summary\n"));
        assertFalse(response.body().contains("java_demo_http_requests_total{"),
            "scraping metrics must not invent earlier HTTP traffic");
    }

    @Test
    void recordsRealRequestCountsErrorsAndDurations() throws Exception {
        assertEquals(200, get("/health").statusCode());
        assertEquals(404, get("/does-not-exist").statusCode());

        HttpResponse<String> response = get("/metrics");
        String body = response.body();
        assertEquals(200, response.statusCode());
        assertTrue(body.contains(
            "java_demo_http_requests_total{method=\"GET\",path=\"/health\",status=\"200\"} 1.0\n"));
        assertTrue(body.contains(
            "java_demo_http_requests_total{method=\"GET\",path=\"unmatched\",status=\"404\"} 1.0\n"));
        assertTrue(body.contains(
            "java_demo_http_request_errors_total{method=\"GET\",path=\"unmatched\",status=\"404\"} 1.0\n"));
        assertTrue(body.contains("java_demo_http_request_duration_seconds_count{method=\"GET\","
            + "path=\"/health\",status=\"200\"} 1.0\n"));
        assertTrue(body.contains("java_demo_http_request_duration_seconds_count{method=\"GET\","
            + "path=\"unmatched\",status=\"404\"} 1.0\n"));
        assertTrue(Double.parseDouble(sample(body,
            "java_demo_http_request_duration_seconds_sum{method=\"GET\",path=\"/health\",status=\"200\"}")) > 0);
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + path))
            .GET()
            .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String sample(String body, String prefix) {
        return body.lines()
            .filter(line -> line.startsWith(prefix + " "))
            .findFirst()
            .map(line -> line.substring((prefix + " ").length()))
            .orElseThrow(() -> new AssertionError("Missing Prometheus sample: " + prefix));
    }
}
