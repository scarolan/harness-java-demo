package demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetailVerticalTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static JsonNode expectedRetail() throws Exception {
        try (InputStream input = RetailVerticalTest.class.getResourceAsStream("/demo/retail-vertical.json")) {
            return MAPPER.readTree(input);
        }
    }

    @Test
    void retailSkinContainsStoreOperationsContent() throws Exception {
        Verticals.Vertical retail = Verticals.find("retail").orElseThrow();
        assertEquals(expectedRetail(), MAPPER.valueToTree(retail));
        assertTrue(retail.art().contains("M3 18h25v20H3z"), "storefront outline");
        assertTrue(retail.art().contains("M25 25h4l2 9h7"), "cart outline");
    }

    @Test
    void retailIsFourthSelectorOptionAndDoomIsLast() throws Exception {
        try (InputStream input = RetailVerticalTest.class.getResourceAsStream("/demo/vertical-options.json")) {
            JsonNode expected = MAPPER.readTree(input);
            Matcher options = Pattern.compile("<option value=\"([^\"]+)\"[^>]*>")
                .matcher(WorkbenchPage.render());
            List<String> ids = new ArrayList<>();
            while (options.find()) {
                ids.add(options.group(1));
            }
            assertEquals(expected, MAPPER.valueToTree(ids));
            assertEquals("retail", expected.get(3).asText());
            assertEquals("doom", expected.get(4).asText());
        }
    }

    @Test
    void unknownVerticalDoesNotResolveToRetail() {
        assertTrue(Verticals.find("unknown").isEmpty());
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
            JsonNode body = MAPPER.readTree(response.body());
            assertEquals(5, body.size());
            assertEquals(expectedRetail(), body.get(4));
            for (int i = 0; i < 3; i++) {
                assertEquals(3, body.get(i).get("operational_feed").size(),
                    "Industry skin should show its own sample feed: " + body.get(i).get("id").asText());
            }
            assertTrue(body.get(3).get("operational_feed").isEmpty(), "DOOM has no industry feed");
        } finally {
            app.stop();
        }
    }
}
