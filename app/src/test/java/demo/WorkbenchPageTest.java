package demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkbenchPageTest {
    private final String html = WorkbenchPage.render();

    @Test
    void fillsEveryPlaceholder() {
        assertFalse(html.contains("{{"), "unfilled placeholder in workbench page");
    }

    @Test
    void rendersLabeledSelectWithOneOptionPerSkin() {
        assertTrue(html.contains("<label for=\"skin-select\">Vertical skin</label>"));
        assertTrue(html.contains("<select id=\"skin-select\" name=\"skin\">"));
        assertFalse(html.contains("type=\"radio\""), "skin picker must be a pulldown, not radios");
        assertFalse(html.contains("<fieldset"), "no radio group fieldset remains");
        for (Verticals.Vertical v : Verticals.all()) {
            assertTrue(html.contains("<option value=\"" + v.id() + "\""), v.id());
            assertTrue(html.contains(">" + v.label() + "</option>"), v.id());
            assertTrue(html.contains("[data-skin=\"" + v.id() + "\"]{--bg:" + v.palette().background()), v.id());
        }
        assertTrue(html.contains("<option value=\"financial\" selected>Financial</option>"));
        assertTrue(html.contains("<body data-skin=\"financial\">"));
    }

    @Test
    void serverRendersDefaultContent() {
        Verticals.Vertical v = Verticals.find(Verticals.DEFAULT_ID).orElseThrow();
        assertTrue(html.contains(v.company()));
        assertTrue(html.contains(v.headline()));
        assertTrue(html.contains("<li>" + v.releaseChecks().get(0) + "</li>"));
    }

    @Test
    void embedsAllSkinsForInstantSwitching() throws Exception {
        Matcher m = Pattern.compile("<script id=\"verticals-data\" type=\"application/json\">(.*?)</script>",
            Pattern.DOTALL).matcher(html);
        assertTrue(m.find(), "embedded vertical data missing");
        JsonNode data = new ObjectMapper().readTree(m.group(1));
        assertEquals(3, data.size());
        assertEquals("health", data.get(1).get("id").asText());
        assertTrue(data.get(2).get("release_checks").isArray());
        assertTrue(data.get(0).get("palette").has("on_accent"));
        assertTrue(data.get(0).has("emoji"));
        assertTrue(data.get(0).has("art"));
        assertTrue(data.get(0).has("stats"));
        assertTrue(data.get(0).has("gradient"));
    }

    @Test
    void hasAccessibilityAndErrorStateHooks() {
        assertTrue(html.contains("<html lang=\"en\">"));
        assertTrue(html.contains("class=\"skip-link\" href=\"#main\""));
        assertTrue(html.contains("id=\"skin-status\" class=\"visually-hidden\" role=\"status\""));
        assertTrue(html.contains("id=\"passport-body\" class=\"panel-body\" aria-live=\"polite\""));
        assertTrue(html.contains("id=\"canary-body\" class=\"panel-body canary-copy\" aria-live=\"polite\""));
        assertTrue(html.contains("Every company shown here is fictional"));
        assertTrue(html.contains("Java Demo"));
        assertTrue(html.contains("role=\"img\" aria-labelledby=\"canary-rings-title\""));
        assertTrue(html.contains("aria-hidden=\"true\">&#128038;</text>"));
        assertTrue(html.contains("class=\"hero-art\" aria-hidden=\"true\""));
    }

    @Test
    void rendersConfiguredDemoHeroEmojiBesideVerticalArtwork() {
        Verticals.Vertical v = Verticals.find(Verticals.DEFAULT_ID).orElseThrow();
        String customized = WorkbenchPage.render("🛠️");

        assertTrue(html.contains("<span id=\"demo-hero-emoji\" class=\"demo-hero-emoji\">🚀</span>"));
        assertTrue(customized.contains("<span id=\"demo-hero-emoji\" class=\"demo-hero-emoji\">🛠️</span>"));
        assertTrue(customized.contains("id=\"v-emoji\" class=\"hero-emoji\">" + v.emoji()));
        assertTrue(customized.contains("<svg class=\"hero-mark\""));
    }

    @Test
    void rendersVisualIdentityAndCanaryRings() {
        Verticals.Vertical v = Verticals.find(Verticals.DEFAULT_ID).orElseThrow();
        assertTrue(html.contains("id=\"v-emoji\" class=\"hero-emoji\">" + v.emoji()));
        assertTrue(html.contains("id=\"v-art\" d=\"" + v.art()));
        assertTrue(html.contains("id=\"v-stats\" class=\"chips\""));
        for (String stat : v.stats()) {
            assertTrue(html.contains(stat));
        }
        assertTrue(html.contains("--glow:" + v.gradient()));
        assertTrue(html.contains("class=\"canary-rings\" viewBox=\"0 0 120 120\" data-state=\"loading\""));
        assertTrue(html.contains("ring-sweep"));
        assertTrue(html.contains("Status rings, not a traffic chart"));
        assertFalse(html.contains("data-state=\"active\""), "rings start loading, never fake an active canary");
    }

    @Test
    void eachVerticalHasDistinctArtwork() {
        var emoji = Verticals.all().stream().map(Verticals.Vertical::emoji).distinct().count();
        var art = Verticals.all().stream().map(Verticals.Vertical::art).distinct().count();
        var gradients = Verticals.all().stream().map(Verticals.Vertical::gradient).distinct().count();
        assertEquals(3, emoji);
        assertEquals(3, art);
        assertEquals(3, gradients);
        for (Verticals.Vertical v : Verticals.all()) {
            assertEquals(3, v.stats().size());
            assertTrue(v.art().length() > 10);
        }
    }

    @Test
    void escapesHtmlAndScriptBreakouts() {
        assertEquals("&lt;b&gt; &amp; &quot;x&quot; &#39;y&#39;", WorkbenchPage.escape("<b> & \"x\" 'y'"));
        assertFalse(WorkbenchPage.verticalsJson().contains("<"));
    }
}
