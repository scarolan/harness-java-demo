package demo;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.stream.Collectors;

public class WorkbenchPage {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static String render() {
        return render(DemoConfig.heroEmoji());
    }

    static String render(String heroEmoji) {
        Verticals.Vertical initial = Verticals.find(Verticals.DEFAULT_ID).orElseThrow();
        return WORKBENCH_HTML
            .replace("{{DEMO_HERO_EMOJI}}", escape(heroEmoji))
            .replace("{{SKIN_CSS}}", skinCss())
            .replace("{{SKIN_OPTIONS}}", skinOptions())
            .replace("{{DEFAULT_SKIN}}", initial.id())
            .replace("{{COMPANY}}", escape(initial.company()))
            .replace("{{TAGLINE}}", escape(initial.tagline()))
            .replace("{{HEADLINE}}", escape(initial.headline()))
            .replace("{{SUMMARY}}", escape(initial.summary()))
            .replace("{{CHECKS}}", listItems(initial.releaseChecks()))
            .replace("{{FOCUS}}", listItems(initial.focusAreas()))
            .replace("{{EMOJI}}", initial.emoji())
            .replace("{{ART}}", initial.art())
            .replace("{{STATS}}", chips(initial.stats()))
            .replace("{{FEED}}", listItems(initial.operationalFeed()))
            .replace("{{DOOM_URL}}", escape(Doom.url()))
            .replace("{{VERTICALS_JSON}}", verticalsJson());
    }

    static String skinCss() {
        return Verticals.all().stream().map(v -> {
            Verticals.Palette p = v.palette();
            return "[data-skin=\"" + v.id() + "\"]{"
                + "--bg:" + p.background() + ";"
                + "--surface:" + p.surface() + ";"
                + "--text:" + p.text() + ";"
                + "--muted:" + p.muted() + ";"
                + "--accent:" + p.accent() + ";"
                + "--on-accent:" + p.onAccent() + ";"
                + "--glow:" + v.gradient() + ";}";
        }).collect(Collectors.joining("\n"));
    }

    private static String skinOptions() {
        return List.of("financial", "health", "manufacturing", "retail", "doom").stream()
            .map(id -> Verticals.find(id).orElseThrow())
            .map(v -> "<option value=\"" + v.id() + "\""
                + (v.id().equals(Verticals.DEFAULT_ID) ? " selected" : "") + ">"
                + escape(v.id().equals("retail") ? "Retail" : v.label()) + "</option>")
            .collect(Collectors.joining("\n      "));
    }

    private static String chips(java.util.List<String> items) {
        return items.stream().map(i -> "<li><span class=\"chip-dot\" aria-hidden=\"true\"></span>"
            + escape(i) + "</li>").collect(Collectors.joining());
    }

    private static String listItems(java.util.List<String> items) {
        return items.stream().map(i -> "<li>" + escape(i) + "</li>").collect(Collectors.joining());
    }

    static String verticalsJson() {
        try {
            // Escaping '<' keeps the JSON from closing its <script> element early
            return MAPPER.writeValueAsString(Verticals.all()).replace("<", "\\u003c");
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize verticals", e);
        }
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static final String WORKBENCH_HTML = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Vertical Demo Workbench | Java Demo</title>
<link rel="stylesheet" href="/static/workbench.css">
<style>
{{SKIN_CSS}}
</style>
</head>
<body data-skin="{{DEFAULT_SKIN}}">
<a class="skip-link" href="#main">Skip to content</a>
<header class="topbar">
  <a class="home-link" href="/">&larr; Java Demo</a>
  <div class="skins">
    <label for="skin-select">Vertical skin</label>
    <select id="skin-select" name="skin">
      {{SKIN_OPTIONS}}
    </select>
  </div>
</header>
<main id="main" tabindex="-1">
  <section id="vertical-hero" class="hero" aria-labelledby="v-headline">
    <div class="hero-art" aria-hidden="true">
      <span id="demo-hero-emoji" class="demo-hero-emoji">{{DEMO_HERO_EMOJI}}</span>
      <span id="v-emoji" class="hero-emoji">{{EMOJI}}</span>
      <svg class="hero-mark" viewBox="0 0 40 44" fill="none" focusable="false">
        <path id="v-art" d="{{ART}}" stroke="currentColor" stroke-width="1.75"
              stroke-linejoin="round" stroke-linecap="round"/>
      </svg>
    </div>
    <div class="hero-copy">
      <p class="eyebrow"><span id="v-company">{{COMPANY}}</span> &middot; <span id="v-tagline">{{TAGLINE}}</span></p>
      <h1 id="v-headline">{{HEADLINE}}</h1>
      <p id="v-summary" class="summary">{{SUMMARY}}</p>
      <ul id="v-stats" class="chips">{{STATS}}</ul>
      <p class="note">Sample content for demos. Every company shown here is fictional.</p>
    </div>
  </section>

  <section id="doom-console" class="doom-console" aria-labelledby="doom-title" hidden>
    <div class="doom-marquee">
      <p class="doom-kicker">Bonus workbench skin // External live demo</p>
      <h1 id="doom-title">HARNESS RUNS DOOM</h1>
      <p class="doom-tagline">Knee-Deep in the Dead</p>
      <span class="doom-scorch" aria-hidden="true"></span>
    </div>
    <div class="doom-cabinet">
      <div class="doom-screen-bar">
        <p class="doom-feed"><span aria-hidden="true"></span> UAC // LIVE FEED</p>
        <a id="doom-open" class="doom-open" href="{{DOOM_URL}}" target="_blank" rel="noopener noreferrer">
          Open DOOM <span aria-hidden="true">&nearr;</span><span class="visually-hidden"> (opens in a new tab)</span>
        </a>
      </div>
      <div id="doom-screen" class="doom-screen" aria-busy="false">
        <iframe id="doom-frame" class="doom-frame" title="DOOM interactive game demo"
                data-src="{{DOOM_URL}}" allow="autoplay; gamepad" allowfullscreen></iframe>
        <div id="doom-loading" class="doom-loading" role="status" aria-live="polite" hidden>
          <span class="doom-loader" aria-hidden="true"></span>
          <p>Loading DOOM&hellip;</p>
          <span>Connecting to the external demo</span>
        </div>
        <div id="doom-error" class="doom-error" role="alert" hidden>
          <p>DOOM could not be loaded.</p>
          <p>Check that the demo is running, then retry or use Open DOOM to launch it directly.</p>
          <button id="doom-retry" class="doom-retry" type="button">Retry DOOM</button>
        </div>
      </div>
      <p class="doom-help">Click inside the game to give it keyboard focus. If embedding is blocked, use Open DOOM.</p>
    </div>
  </section>

  <div id="vertical-panels" class="grid">
    <section class="panel" aria-labelledby="checks-title">
      <h2 id="checks-title"><span aria-hidden="true">&#9989;</span> Typical release checks</h2>
      <ul id="v-checks" class="list">{{CHECKS}}</ul>
    </section>
    <section class="panel" aria-labelledby="focus-title">
      <h2 id="focus-title"><span aria-hidden="true">&#128241;</span> Apps in scope</h2>
      <ul id="v-focus" class="list">{{FOCUS}}</ul>
    </section>
    <section id="v-feed-panel" class="panel" aria-labelledby="feed-title" hidden>
      <h2 id="feed-title"><span aria-hidden="true">&#128203;</span> Operational feed <span class="panel-sub">sample activity</span></h2>
      <ul id="v-feed" class="list">{{FEED}}</ul>
    </section>
    <section class="panel wide" aria-labelledby="passport-title">
      <h2 id="passport-title"><span aria-hidden="true">&#128211;</span> Release passport</h2>
      <div id="passport-body" class="panel-body" aria-live="polite" aria-busy="true">
        <p class="muted">Loading release passport&hellip;</p>
      </div>
    </section>
    <section class="panel wide" aria-labelledby="canary-title">
      <h2 id="canary-title"><span aria-hidden="true">&#128038;</span> Canary <span class="panel-sub">live status, no simulated traffic</span></h2>
      <div class="canary-layout">
        <div>
          <svg class="canary-rings" viewBox="0 0 120 120" data-state="loading"
               role="img" aria-labelledby="canary-rings-title" focusable="false">
            <title id="canary-rings-title">Canary status loading</title>
            <circle class="ring ring-outer" cx="60" cy="60" r="55"/>
            <circle class="ring ring-mid" cx="60" cy="60" r="45"/>
            <circle class="ring ring-pulse" cx="60" cy="60" r="40"/>
            <circle class="ring ring-sweep" cx="60" cy="60" r="50"/>
            <circle class="core" cx="60" cy="60" r="26"/>
            <text class="bird" x="60" y="61" aria-hidden="true">&#128038;</text>
          </svg>
          <p class="canary-caption">Status rings, not a traffic chart</p>
        </div>
        <div id="canary-body" class="panel-body canary-copy" aria-live="polite" aria-busy="true">
          <p class="muted">Loading canary status&hellip;</p>
        </div>
      </div>
    </section>
  </div>
  <p id="skin-status" class="visually-hidden" role="status"></p>
</main>
<footer class="footer">Java Demo &mdash; Deployed by Harness &middot; Demo content, not production data</footer>
<script id="verticals-data" type="application/json">{{VERTICALS_JSON}}</script>
<script src="/static/workbench.js" defer></script>
</body>
</html>""";
}
