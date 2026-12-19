package demo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the CSS rules that keep narrow viewports (e.g. 390px) free of horizontal
 * overflow. The real measured check is scripts/check-responsive.mjs (headless Chromium);
 * these assertions stop a refactor from silently dropping the rules it relies on.
 */
class WorkbenchCssTest {
    private static String css() {
        try (InputStream in = WorkbenchCssTest.class.getResourceAsStream("/static/workbench.css")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException | NullPointerException e) {
            throw new IllegalStateException("workbench.css not readable", e);
        }
    }

    @Test
    void longValuesWrapAnywhere() {
        String css = css();
        assertTrue(css.contains(".facts dd { font-weight: 600; overflow-wrap: anywhere; }"));
        assertTrue(css.contains(".panel-body, .list li { min-width: 0; overflow-wrap: anywhere; }"));
        assertTrue(css.contains(".eyebrow, .hero h1, .summary, .note { overflow-wrap: anywhere; }"));
        assertTrue(css.contains("overflow-x: hidden"));
    }

    @Test
    void flexAndGridChildrenCanShrink() {
        String css = css();
        assertTrue(css.contains(".grid > * { min-width: 0; }"), "grid items must be allowed to shrink");
        assertTrue(css.contains(".grid { display: flex; flex-wrap: wrap; gap: 1rem; min-width: 0; }"),
            "visible cards share the available row instead of leaving an empty grid column");
        assertTrue(css.contains(".grid > .panel { flex: 1 1 300px; }"));
        assertTrue(css.contains(".panel.wide { flex-basis: 100%; min-width: 0; }"));
        assertTrue(css.contains(".hero-copy { grid-area: copy; min-width: 0; max-width: 68ch; }"));
        assertTrue(css.contains(".canary-layout > * { min-width: 0; max-width: 100%; }"));
        assertTrue(css.contains("grid-template-columns: minmax(0, max-content) minmax(0, 1fr)"),
            "fact rows must not size to their longest value");
    }

    @Test
    void wideHeroBalancesCopyWithLargeEmojiOnly() {
        String css = css();
        assertTrue(css.contains("grid-template-columns: minmax(0, 1fr) minmax(240px, 300px)"));
        assertTrue(css.contains("grid-template-areas: \"copy art\""));
        assertTrue(css.contains("grid-area: art; justify-self: end; width: 100%; max-width: 300px; min-height: 240px;"));
        assertTrue(css.contains(".hero-emoji { font-size: 6rem;"));
        assertFalse(css.contains(".hero-mark"));
        assertFalse(css.contains(".hero-art::before"));
        assertFalse(css.contains(".hero-art::after"));
        assertTrue(css.contains(".demo-build-badge"), "configured emoji becomes a small passport badge");
    }

    @Test
    void chipsWrapInsteadOfRunningOffScreen() {
        String css = css();
        assertTrue(css.contains(".chips { list-style: none; display: flex; flex-wrap: wrap;"));
        assertTrue(css.contains("max-width: 100%; min-width: 0; overflow-wrap: anywhere; white-space: normal;"));
    }

    @Test
    void doomSkinUsesResponsiveArcadeStyling() {
        String css = css();
        assertTrue(css.contains("body[data-skin=\"doom\"]"));
        assertTrue(css.contains(".doom-marquee h1"));
        assertTrue(css.contains("clip-path: polygon("));
        assertTrue(css.contains(".doom-screen {\n  position: relative; width: 100%; min-height: 360px; aspect-ratio: 16 / 9;"));
        assertTrue(css.contains(".doom-screen, .doom-frame { min-height: 260px; }"));
        assertTrue(css.contains(".doom-open { width: 100%; }"));
        assertTrue(css.contains(".doom-loader, .doom-marquee::before, .bonus-toast:not([hidden]) { animation: none; }"));
        assertFalse(css.contains(".doom-scorch"));
    }

    @Test
    void doomDesktopTitleIsOneLineAndMobileTitleStillWraps() {
        String css = css();
        assertTrue(css.contains("@media (min-width: 769px) {\n  .doom-marquee h1 {\n"
            + "    max-width: 100%;\n    font-size: clamp(2.75rem, 7vw, 6rem);\n"
            + "    white-space: nowrap;\n  }\n}"));
        assertTrue(css.contains(".doom-marquee h1 { font-size: clamp(2.7rem, 15vw, 4.5rem); }"));
        assertTrue(css.contains("text-transform: uppercase; overflow-wrap: anywhere;"));
    }

    @Test
    void bonusUnlockHasFocusFallbackAndReducedMotion() {
        String css = css();
        assertTrue(css.contains(".bonus-unlock:focus"));
        assertTrue(css.contains(".bonus-toast:not([hidden]) { animation: bonus-pop 0.25s ease-out; }"));
        assertTrue(css.contains(".bonus-toast { left: 1rem; right: 1rem; text-align: center; }"));
        assertTrue(css.contains(".doom-loader, .doom-marquee::before, .bonus-toast:not([hidden]) { animation: none; }"));
    }

    @Test
    void narrowViewportRulesArePresent() {
        String css = css();
        assertTrue(css.contains("@media (max-width: 600px)"));
        assertTrue(css.contains("#skin-select { width: 100%; }"));
        assertTrue(css.contains(".hero-copy { width: 100%; max-width: none; }"));
        assertTrue(css.contains(".hero { display: flex; flex-direction: column; align-items: stretch;"));
        assertTrue(css.contains(".canary-copy { flex-basis: 100%; }"));
        assertTrue(css.contains("@media (prefers-reduced-motion: reduce)"));
    }
}
