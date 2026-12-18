package demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VerticalsTest {
    @Test
    void offersFinancialHealthManufacturingAndRetail() {
        List<String> ids = Verticals.all().stream().map(Verticals.Vertical::id).toList();
        assertEquals(List.of("financial", "health", "manufacturing", "retail"), ids);
        assertTrue(Verticals.find(Verticals.DEFAULT_ID).isPresent());
        assertTrue(Verticals.find("retail").isPresent());
    }

    @Test
    void retailSkinContainsStoreOperationsContent() {
        Verticals.Vertical retail = Verticals.find("retail").orElseThrow();
        assertEquals("Acme Retail", retail.label());
        assertEquals("Northstar Retail Group", retail.company());
        assertEquals("Fictional omnichannel retailer", retail.tagline());
        assertEquals("Launch retail experiences without losing sight of the store floor", retail.headline());
        assertTrue(retail.summary().contains("accurate prices and stock"));
        assertEquals("\uD83D\uDECD\uFE0F", retail.emoji());
        assertTrue(retail.art().contains("M3 18h25v20H3z"), "storefront outline");
        assertTrue(retail.art().contains("M25 25h4l2 9h7"), "cart outline");
        assertEquals(List.of(
            "Same-day fulfillment: 96%",
            "Inventory accuracy: 99.4%",
            "Returns: 4.2%"), retail.stats());
        assertEquals(List.of(
            "09:42 - Spring promotion published to web and mobile",
            "09:35 - Inventory sync completed across 128 stores",
            "09:18 - Midwest same-day order wave released to fulfillment"), retail.operationalFeed());
        assertEquals(List.of(
            "Promotion start and end times verified across channels",
            "Pricing and tax calculations checked against signed-off fixtures",
            "Inventory sync and oversell safeguards tested",
            "Customer-data retention and consent handling reviewed"), retail.releaseChecks());
        assertEquals(List.of("Online storefront", "Store associate app", "Fulfillment console"),
            retail.focusAreas());
    }

    @Test
    void retailContentIsAvailableThroughVerticalsEndpoint() throws Exception {
        Javalin app = App.createApp().start(0);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + app.port() + "/api/verticals"))
                .GET()
                .build();
            HttpResponse<String> response = HttpClient.newHttpClient().send(
                request, HttpResponse.BodyHandlers.ofString());

            assertEquals(200, response.statusCode());
            assertTrue(response.headers().firstValue("Content-Type").orElse("")
                .contains("application/json"));
            JsonNode body = new ObjectMapper().readTree(response.body());
            assertEquals(4, body.size());
            JsonNode retail = body.get(3);
            assertEquals("retail", retail.get("id").asText());
            assertEquals("Northstar Retail Group", retail.get("company").asText());
            assertEquals("Same-day fulfillment: 96%", retail.get("stats").get(0).asText());
            assertEquals("Inventory accuracy: 99.4%", retail.get("stats").get(1).asText());
            assertEquals("Returns: 4.2%", retail.get("stats").get(2).asText());
            assertEquals(3, retail.get("operational_feed").size());
            assertEquals("Inventory sync and oversell safeguards tested",
                retail.get("release_checks").get(2).asText());
            assertEquals("Customer-data retention and consent handling reviewed",
                retail.get("release_checks").get(3).asText());
            for (int i = 0; i < 3; i++) {
                assertTrue(body.get(i).get("operational_feed").isEmpty(),
                    "Existing skin should not show a retail feed: " + body.get(i).get("id").asText());
            }
        } finally {
            app.stop();
        }
    }

    @Test
    void eachVerticalHasItsOwnContent() {
        Set<String> companies = new HashSet<>();
        Set<String> headlines = new HashSet<>();
        for (Verticals.Vertical v : Verticals.all()) {
            assertFalse(v.label().isBlank());
            assertFalse(v.summary().isBlank());
            assertTrue(v.tagline().startsWith("Fictional"), () -> v.id() + " should be marked fictional");
            assertTrue(v.releaseChecks().size() >= 3, () -> v.id() + " needs release checks");
            assertFalse(v.focusAreas().isEmpty());
            assertFalse(v.emoji().isBlank());
            assertFalse(v.art().isBlank());
            assertEquals(3, v.stats().size());
            assertTrue(v.gradient().matches("#[0-9a-f]{6}"), "glow color must be a hex color");
            companies.add(v.company());
            headlines.add(v.headline());
        }
        assertEquals(4, companies.size());
        assertEquals(4, headlines.size());
    }

    @Test
    void palettesAreDistinct() {
        Set<String> accents = new HashSet<>();
        Set<String> backgrounds = new HashSet<>();
        for (Verticals.Vertical v : Verticals.all()) {
            accents.add(v.palette().accent());
            backgrounds.add(v.palette().background());
        }
        assertEquals(4, accents.size());
        assertEquals(4, backgrounds.size());
    }

    @Test
    void palettesMeetWcagAaContrast() {
        for (Verticals.Vertical v : Verticals.all()) {
            Verticals.Palette p = v.palette();
            // Body text, muted text and accent-colored text (links, eyebrow) need 4.5:1
            assertContrast(v.id() + " text/background", p.text(), p.background(), 4.5);
            assertContrast(v.id() + " text/surface", p.text(), p.surface(), 4.5);
            assertContrast(v.id() + " muted/background", p.muted(), p.background(), 4.5);
            assertContrast(v.id() + " muted/surface", p.muted(), p.surface(), 4.5);
            assertContrast(v.id() + " accent/background", p.accent(), p.background(), 4.5);
            assertContrast(v.id() + " accent/surface", p.accent(), p.surface(), 4.5);
            assertContrast(v.id() + " on-accent/accent", p.onAccent(), p.accent(), 4.5);
        }
    }

    @Test
    void contrastMathMatchesKnownValues() {
        assertEquals(21.0, contrast("#000000", "#ffffff"), 0.01);
        assertEquals(1.0, contrast("#777777", "#777777"), 0.001);
        assertEquals(4.48, contrast("#777777", "#ffffff"), 0.01);
    }

    private static void assertContrast(String what, String fg, String bg, double min) {
        double ratio = contrast(fg, bg);
        assertTrue(ratio >= min, () -> what + " contrast " + String.format("%.2f", ratio) + " < " + min);
    }

    static double contrast(String a, String b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(String hex) {
        int rgb = Integer.parseInt(hex.substring(1), 16);
        return 0.2126 * channel((rgb >> 16) & 0xff)
            + 0.7152 * channel((rgb >> 8) & 0xff)
            + 0.0722 * channel(rgb & 0xff);
    }

    private static double channel(int c) {
        double s = c / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }
}
