package demo;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Exact content contracts for the vertical records used by the workbench and its API. */
class VerticalContentTest {
    @Test
    void everyVerticalRecordMatchesItsCompleteExpectedContent() {
        List<Verticals.Vertical> expected = List.of(
            new Verticals.Vertical(
                "financial",
                "Financial",
                "Granite Harbor Bank",
                "Fictional retail bank",
                "Ship payment features without losing the audit trail",
                "Every release to the payments portal carries change evidence an auditor can follow.",
                List.of(
                    "Change ticket linked to the release",
                    "Segregation of duties on the production approval",
                    "Cardholder-data scope reviewed",
                    "Rollback plan recorded before deploy"),
                List.of("Payments portal", "Fraud alerts", "Statement downloads"),
                new Verticals.Palette("#0b1d33", "#12294a", "#f2f5fa", "#b8c4d6", "#e8b84a", "#0b1d33"),
                "🏦",
                "M4 26 20 12l16 14M8 24v14M20 24v14M32 24v14M4 40h32M2 24h36",
                List.of("Change evidence", "Approval trail", "Fast rollback"),
                List.of(
                    "09:48 - Sample fraud review assigned to an analyst",
                    "09:36 - Sample payment settlement reconciled",
                    "09:21 - Sample statement export completed"),
                "#1b3a6b"),
            new Verticals.Vertical(
                "health",
                "Health",
                "Bluefern Health Network",
                "Fictional regional care provider",
                "Update the patient portal while protecting patient data",
                "Releases to the scheduling and records apps are reviewed for privacy impact first.",
                List.of(
                    "Privacy impact review completed",
                    "No patient data in logs or test fixtures",
                    "Accessibility check on patient-facing screens",
                    "Clinical stakeholder sign-off"),
                List.of("Appointment scheduling", "Lab results", "Care team messaging"),
                new Verticals.Palette("#f4faf8", "#ffffff", "#0f2e2a", "#3d5f5a", "#0b6e63", "#ffffff"),
                "🏥",
                "M18 8h4v8h8v4h-8v8h-4v-8h-8v-4h8Z",
                List.of("Privacy review", "Accessible UI", "Clinical sign-off"),
                List.of(
                    "09:46 - Sample appointment reminder queued",
                    "09:31 - Sample lab result review assigned",
                    "09:17 - Sample care-team handoff recorded"),
                "#d3ece4"),
            new Verticals.Vertical(
                "manufacturing",
                "Manufacturing",
                "Ironvale Fabrication",
                "Fictional precision parts maker",
                "Roll out plant-floor software between shifts, not during them",
                "Releases to line-side apps are scheduled around production and can be reverted fast.",
                List.of(
                    "Deploy window agreed with plant operations",
                    "Line-side terminals tested on the target build",
                    "Quality records export verified",
                    "Operator runbook updated"),
                List.of("Work order tracking", "Quality inspections", "Machine maintenance"),
                new Verticals.Palette("#1c1c1e", "#2a2a2d", "#f5f5f5", "#c2c2c7", "#ff9f1c", "#1c1c1e"),
                "🏭",
                "M20 4a6 6 0 1 0 0 12 6 6 0 0 0 0-12Zm0 4a2 2 0 1 1 0 4 2 2 0 0 1 0-4ZM20 20l3 3 7-1 2 5-4 3 1 7-6 1-3-4-3 4-6-1 1-7-4-3 2-5 7 1Z",
                List.of("Shift-safe deploys", "Line-side tested", "Operator runbook"),
                List.of(
                    "09:44 - Sample quality hold logged for inspection",
                    "09:29 - Sample maintenance handoff acknowledged",
                    "09:12 - Sample shift deployment scheduled"),
                "#4a3a1e"),
            new Verticals.Vertical(
                "doom",
                "Can it run Doom?",
                "UAC Arcade",
                "Fictional combat terminal",
                "Can it run Doom?",
                "A full-metal arcade shell for the real DOOM demo, loaded from your local demo service.",
                List.of(
                    "External DOOM demo reachable",
                    "Keyboard focus available to the game",
                    "Direct launch link available"),
                List.of("Black steel", "Blood-red accents", "Ember glow"),
                new Verticals.Palette("#080808", "#151515", "#f5f2ed", "#c7bdb4", "#ff4438", "#090909"),
                "🔥",
                "M4 4h32v36H4ZM10 10h20v10H10ZM10 26h20M14 32h12",
                List.of("Real DOOM demo", "Port-forward 30666", "Bonus skin"),
                List.of(),
                "#6b120c"),
            new Verticals.Vertical(
                "retail",
                "Acme Retail",
                "Northstar Retail Group",
                "Fictional omnichannel retailer",
                "Launch retail experiences without losing sight of the store floor",
                "Northstar coordinates storefront, inventory, and fulfillment releases so every promotion reaches customers with accurate prices and stock.",
                List.of(
                    "Promotion start and end times verified across channels",
                    "Pricing and tax calculations checked against signed-off fixtures",
                    "Inventory sync and oversell safeguards tested",
                    "Customer-data retention and consent handling reviewed"),
                List.of("Online storefront", "Store associate app", "Fulfillment console"),
                new Verticals.Palette("#211332", "#322047", "#fff7fb", "#d8c8e2", "#ff9b8f", "#211332"),
                "🛍️",
                "M3 18h25v20H3zM2 18l4-12h20l4 12M3 18c0 3 5 3 5 0 0 3 5 3 5 0 0 3 5 3 5 0 0 3 5 3 5 0 0 3 5 3 5 0M8 38V27h7v11M25 25h4l2 9h7l-2-6h-6M32 40a1 1 0 1 0 .01 0M37 40a1 1 0 1 0 .01 0",
                List.of("Same-day fulfillment: 96%", "Inventory accuracy: 99.4%", "Returns: 4.2%"),
                List.of(
                    "09:42 - Spring promotion published to web and mobile",
                    "09:35 - Inventory sync completed across 128 stores",
                    "09:18 - Midwest same-day order wave released to fulfillment"),
                "#563064")
        );

        assertEquals(expected, Verticals.all());
        for (Verticals.Vertical expectedVertical : expected) {
            Verticals.Vertical actual = Verticals.find(expectedVertical.id()).orElseThrow();
            assertAll(expectedVertical.id(),
                () -> assertEquals(expectedVertical, actual),
                () -> assertEquals(expectedVertical.hashCode(), actual.hashCode()),
                () -> assertVerticalAccessors(expectedVertical, actual));
        }
    }

    private static void assertVerticalAccessors(Verticals.Vertical expected, Verticals.Vertical actual) {
        assertAll(
            () -> assertEquals(expected.id(), actual.id()),
            () -> assertEquals(expected.label(), actual.label()),
            () -> assertEquals(expected.company(), actual.company()),
            () -> assertEquals(expected.tagline(), actual.tagline()),
            () -> assertEquals(expected.headline(), actual.headline()),
            () -> assertEquals(expected.summary(), actual.summary()),
            () -> assertEquals(expected.releaseChecks(), actual.releaseChecks()),
            () -> assertEquals(expected.focusAreas(), actual.focusAreas()),
            () -> assertEquals(expected.emoji(), actual.emoji()),
            () -> assertEquals(expected.art(), actual.art()),
            () -> assertEquals(expected.stats(), actual.stats()),
            () -> assertEquals(expected.operationalFeed(), actual.operationalFeed()),
            () -> assertEquals(expected.gradient(), actual.gradient()),
            () -> assertAll("palette",
                () -> assertEquals(expected.palette().background(), actual.palette().background()),
                () -> assertEquals(expected.palette().surface(), actual.palette().surface()),
                () -> assertEquals(expected.palette().text(), actual.palette().text()),
                () -> assertEquals(expected.palette().muted(), actual.palette().muted()),
                () -> assertEquals(expected.palette().accent(), actual.palette().accent()),
                () -> assertEquals(expected.palette().onAccent(), actual.palette().onAccent())));
    }
}
