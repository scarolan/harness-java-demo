package demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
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
        for (Verticals.Vertical v : Verticals.all().stream().filter(v -> !v.id().equals("doom")).toList()) {
            assertTrue(html.contains("<option value=\"" + v.id() + "\""), v.id());
            String optionLabel = v.id().equals("retail") ? "Retail" : v.label();
            assertTrue(html.contains(">" + optionLabel + "</option>"), v.id());
            assertTrue(html.contains("[data-skin=\"" + v.id() + "\"]{--bg:" + v.palette().background()), v.id());
        }
        assertTrue(html.contains("<option value=\"financial\" selected>Financial</option>"));
        assertTrue(html.contains("<body data-skin=\"financial\">"));

        Matcher options = Pattern.compile("<option value=\"([^\"]+)\"[^>]*>([^<]+)</option>").matcher(html);
        var actualOptions = new ArrayList<String>();
        while (options.find()) {
            actualOptions.add(options.group(1) + "=" + options.group(2));
        }
        assertEquals(List.of(
            "financial=Financial",
            "health=Health",
            "manufacturing=Manufacturing",
            "retail=Retail"), actualOptions);
        assertFalse(html.contains("<option value=\"retail\">Acme Retail</option>"));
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
        assertEquals(5, data.size());
        assertEquals("health", data.get(1).get("id").asText());
        assertTrue(data.get(2).get("release_checks").isArray());
        assertEquals("doom", data.get(3).get("id").asText());
        assertEquals("retail", data.get(4).get("id").asText());
        assertEquals("Acme Retail", data.get(4).get("label").asText(), "only the option label changes");
        assertEquals("Northstar Retail Group", data.get(4).get("company").asText());
        assertEquals(3, data.get(4).get("stats").size());
        for (int i : new int[] {0, 1, 2, 4}) {
            assertEquals(3, data.get(i).get("operational_feed").size(), data.get(i).get("id").asText());
        }
        assertTrue(data.get(3).get("operational_feed").isEmpty(), "DOOM has no industry feed");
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
        assertTrue(html.contains("id=\"v-feed-panel\" class=\"panel\" aria-labelledby=\"feed-title\" hidden"));
        assertTrue(html.contains("Operational feed <span class=\"panel-sub\">sample activity</span>"));
        assertTrue(html.contains("<li>09:48 - Sample fraud review assigned to an analyst</li>"));
    }

    @Test
    void rendersConfiguredDemoEmojiAsPassportBadge() {
        Verticals.Vertical v = Verticals.find(Verticals.DEFAULT_ID).orElseThrow();
        String customized = WorkbenchPage.render("🛠️");

        assertTrue(html.contains("<span class=\"demo-build-badge\"><span id=\"demo-build-emoji\" aria-hidden=\"true\">" + DemoConfig.heroEmoji() + "</span> Demo build</span>"));
        assertTrue(customized.contains("<span class=\"demo-build-badge\"><span id=\"demo-build-emoji\" aria-hidden=\"true\">🛠️</span> Demo build</span>"));
        assertTrue(customized.contains("id=\"v-emoji\" class=\"hero-emoji\">" + v.emoji()));
        String hero = customized.substring(customized.indexOf("<section id=\"vertical-hero\""),
            customized.indexOf("</section>", customized.indexOf("<section id=\"vertical-hero\"")));
        assertFalse(hero.contains("demo-build"));
        assertFalse(hero.contains("<svg"));
    }

    @Test
    void rendersVisualIdentityAndCanaryRings() {
        Verticals.Vertical v = Verticals.find(Verticals.DEFAULT_ID).orElseThrow();
        assertTrue(html.contains("id=\"v-emoji\" class=\"hero-emoji\">" + v.emoji()));
        assertFalse(html.contains("class=\"hero-mark\""));
        assertFalse(html.contains("id=\"v-art\""));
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
        assertEquals(5, emoji);
        assertEquals(5, art);
        assertEquals(5, gradients);
        for (Verticals.Vertical v : Verticals.all()) {
            assertEquals(3, v.stats().size());
            assertTrue(v.art().length() > 10);
        }
    }

    @Test
    void doomConsoleExistsButBonusIsHiddenByDefault() {
        assertTrue(html.contains("<section id=\"doom-console\" class=\"doom-console\" aria-labelledby=\"doom-title\" hidden>"));
        assertFalse(html.contains("<option value=\"doom\""), "DOOM is hidden until the bonus unlock");
        assertTrue(html.contains("id=\"bonus-unlock\" class=\"visually-hidden bonus-unlock\""));
        assertTrue(html.contains(">Unlock bonus demo skin</button>"));
        assertTrue(html.contains("id=\"bonus-toast\" class=\"bonus-toast\" role=\"status\" aria-live=\"polite\" aria-atomic=\"true\" hidden"));
        assertFalse(html.contains("ArrowUp"), "the unlock sequence is not exposed visually");
        assertTrue(html.contains("<h1 id=\"doom-title\">HARNESS RUNS DOOM</h1>"));
        assertTrue(html.contains("<p class=\"doom-tagline\">Knee-Deep in the Dead</p>"));
        assertFalse(html.contains("Black steel. Blood red. The real DOOM demo"));
        assertTrue(html.contains("title=\"DOOM interactive game demo\""));
        assertTrue(html.contains("data-src=\"http://localhost:30666\""));
        assertTrue(html.contains("href=\"http://localhost:30666\" target=\"_blank\" rel=\"noopener noreferrer\""));
        assertTrue(html.contains("Open DOOM"));
        assertTrue(html.contains("id=\"doom-loading\" class=\"doom-loading\" role=\"status\" aria-live=\"polite\" hidden"));
        assertTrue(html.contains("id=\"doom-error\" class=\"doom-error\" role=\"alert\" hidden"));
        assertTrue(html.contains("id=\"doom-retry\""));
        assertTrue(html.contains("allowfullscreen"));
        assertFalse(html.contains("<canvas"), "the workbench must embed DOOM, not recreate it");
        assertFalse(html.contains("doom-scorch"), "no decorative hero illustration");
    }

    @Test
    void escapesHtmlAndScriptBreakouts() {
        assertEquals("&lt;b&gt; &amp; &quot;x&quot; &#39;y&#39;", WorkbenchPage.escape("<b> & \"x\" 'y'"));
        assertFalse(WorkbenchPage.verticalsJson().contains("<"));
    }
}
