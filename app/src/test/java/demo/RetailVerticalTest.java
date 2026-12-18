package demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetailVerticalTest {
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
}
