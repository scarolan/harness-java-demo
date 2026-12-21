package demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppTest {
    private static Javalin app;
    private static int port;
    private static HttpClient client;

    @BeforeAll
    static void setUp() {
        app = App.createApp().start(0);
        port = app.port();
        client = HttpClient.newHttpClient();
    }

    @AfterAll
    static void tearDown() {
        if (app != null) {
            app.stop();
        }
    }

    @Test
    void usesDefaultPortWhenPortIsNotSet() {
        org.junit.jupiter.api.Assumptions.assumeTrue(System.getenv("PORT") == null);
        assertEquals(8080, App.getPort());
    }

    @Test
    void rootRedirectsToTheWorkbench() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + "/"))
            .GET()
            .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(302, response.statusCode());
        assertEquals("/workbench", response.headers().firstValue("Location").orElse(""));
    }

    @Test
    void testIndexEndpoint() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + "/about"))
            .GET()
            .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("text/html"));
        assertTrue(response.body().contains("Java Demo"));
        assertTrue(response.body().contains("Deployed by Harness"));
        assertTrue(response.body().contains("href=\"/workbench\""));
    }

    @Test
    void testHealthEndpoint() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + "/health"))
            .GET()
            .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"));
        assertTrue(response.body().contains("\"status\":\"healthy\"") || response.body().contains("\"status\": \"healthy\""),
            () -> "/health should report status \"healthy\", got: " + response.body());
        assertTrue(response.body().contains("uptime"));
    }

    @Test
    void testVersionEndpoint() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + "/version"))
            .GET()
            .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"));
        assertTrue(response.body().contains("version"));
        assertTrue(response.body().contains("hostname"));
    }

    @Test
    void testRuntimeEndpoint() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + "/runtime"))
            .GET()
            .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"));
        assertTrue(response.body().contains("java_version"));
        assertTrue(response.body().contains("heap_max_mb"));
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + path))
            .GET()
            .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void testWorkbenchPageAndAssets() throws Exception {
        HttpResponse<String> page = get("/workbench");
        assertEquals(200, page.statusCode());
        assertTrue(page.headers().firstValue("Content-Type").orElse("").contains("text/html"));
        assertTrue(page.body().contains("Vertical Demo Workbench"));
        assertTrue(page.body().contains("<select id=\"skin-select\""));
        assertTrue(page.body().contains("Can it run Doom?"));
        assertFalse(page.body().contains("<option value=\"doom\""));
        assertTrue(page.body().contains("title=\"DOOM interactive game demo\""));
        assertTrue(page.body().contains("data-src=\"http://localhost:30666\""));
        assertTrue(page.body().contains("id=\"demo-build-emoji\" aria-hidden=\"true\">" + DemoConfig.heroEmoji() + "</span> Demo build"));
        assertFalse(page.body().contains("class=\"hero-mark\""));

        HttpResponse<String> css = get("/static/workbench.css");
        assertEquals(200, css.statusCode());
        assertTrue(css.body().contains("prefers-reduced-motion"));

        HttpResponse<String> js = get("/static/workbench.js");
        assertEquals(200, js.statusCode());
        assertTrue(js.body().contains("/api/release-passport"));
        assertTrue(js.body().contains("/api/canary"));
        assertTrue(js.body().contains("doomFrame.addEventListener('error'"));
    }

    @Test
    void testVerticalsEndpoint() throws Exception {
        HttpResponse<String> response = get("/api/verticals");
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"));
        JsonNode body = new ObjectMapper().readTree(response.body());
        assertEquals(5, body.size());
        assertEquals("financial", body.get(0).get("id").asText());
        assertEquals("doom", body.get(3).get("id").asText());
        assertTrue(body.get(0).has("release_checks"));
    }

    @Test
    void testReleasePassportEndpoint() throws Exception {
        HttpResponse<String> response = get("/api/release-passport");
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"));
        JsonNode passport = new ObjectMapper().readTree(response.body());
        assertEquals("not_reported", passport.get("signature").get("status").asText());
        assertFalse(passport.get("signature").get("verified").asBoolean());
        assertTrue(passport.has("environment"));
        assertTrue(passport.has("image"));
        assertTrue(passport.has("digest"));
        assertTrue(passport.has("commit"));
        assertTrue(passport.has("built_by"));
        assertTrue(passport.has("hostname"));
        assertTrue(passport.has("sbom"));
        assertEquals("not_recorded", passport.get("approved_by").get("status").asText());
        assertEquals("not_available", passport.get("ai_verdict").get("status").asText());
    }

    @Test
    void testCanaryEndpoint() throws Exception {
        HttpResponse<String> first = get("/api/canary");
        HttpResponse<String> second = get("/api/canary");
        assertEquals(200, first.statusCode());
        assertTrue(first.headers().firstValue("Content-Type").orElse("").contains("application/json"));
        JsonNode body = new ObjectMapper().readTree(first.body());
        assertEquals("stable", body.get("state").asText());
        assertFalse(body.get("canary_active").asBoolean());
        assertTrue(body.get("canary_version").isNull());
        assertEquals(first.body(), second.body());
    }
}
