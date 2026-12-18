package demo;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReleasePassportTest {
    private static final String UNKNOWN = "unknown (not set at deploy time)";

    private static Map<String, Object> passportWith(Function<String, String> env) {
        return ReleasePassport.snapshot(env);
    }

    private static Map<?, ?> section(String field) {
        return (Map<?, ?>) passportWith(name -> null).get(field);
    }

    @Test
    void includesEveryRequestedField() {
        Map<String, Object> passport = passportWith(name -> null);
        List<String> required = List.of("version", "environment", "image", "digest", "commit",
            "built_by", "signature", "provenance", "approved_by", "pipeline_run", "hostname",
            "sbom", "ai_verdict");
        for (String field : required) {
            assertTrue(passport.containsKey(field), () -> "missing passport field: " + field);
        }
        assertEquals("demo-app", passport.get("service"));
        assertEquals(HostInfo.getVersion(), passport.get("version"));
        assertEquals(HostInfo.getHostname(), passport.get("hostname"));
    }

    @Test
    void localBuildMetadataIsUnknownRatherThanInvented() {
        Map<String, Object> passport = passportWith(name -> null);
        for (String field : List.of("environment", "image", "digest", "commit", "built_by")) {
            assertEquals(UNKNOWN, passport.get(field), field);
        }
        assertNull(section("pipeline_run").get("id"));
        assertNull(section("pipeline_run").get("url"));
        assertNull(section("sbom").get("name"));
    }

    @Test
    void readsDeployTimeEnvironmentVariables() {
        Map<String, String> vars = Map.of(
            "APP_ENVIRONMENT", "prod",
            "IMAGE", "scdemo.harness.io/oci/docker/harness-java-demo:build-79",
            "IMAGE_DIGEST", "sha256:0123abc",
            "GIT_COMMIT", "  abc1234  ",
            "BUILT_BY", "Harness pipeline",
            "PIPELINE_RUN_ID", "79",
            "PIPELINE_RUN_URL", "https://app.harness.io/executions/79",
            "SBOM_NAME", "harness-java-demo-build-79.spdx.json");
        Map<String, Object> passport = passportWith(vars::get);
        assertEquals("prod", passport.get("environment"));
        assertEquals("scdemo.harness.io/oci/docker/harness-java-demo:build-79", passport.get("image"));
        assertEquals("sha256:0123abc", passport.get("digest"));
        assertEquals("abc1234", passport.get("commit"), "values are trimmed");
        assertEquals("Harness pipeline", passport.get("built_by"));
        assertEquals("79", ((Map<?, ?>) passport.get("pipeline_run")).get("id"));
        assertEquals("https://app.harness.io/executions/79",
            ((Map<?, ?>) passport.get("pipeline_run")).get("url"));
        assertEquals("harness-java-demo-build-79.spdx.json",
            ((Map<?, ?>) passport.get("sbom")).get("name"));
    }

    @Test
    void blankEnvironmentValuesFallBackToUnknown() {
        for (String blank : new String[] {null, "", "   "}) {
            Map<String, Object> passport = passportWith(name -> blank);
            assertEquals(UNKNOWN, passport.get("image"));
            assertEquals(UNKNOWN, passport.get("commit"));
            assertNull(((Map<?, ?>) passport.get("pipeline_run")).get("id"));
        }
    }

    @Test
    void reportsUnsignedUnverifiedAndNoProvenance() {
        Map<?, ?> signature = section("signature");
        assertEquals("unsigned", signature.get("status"));
        assertEquals(false, signature.get("signed"));
        assertEquals(false, signature.get("verified"));
        assertTrue(signature.get("detail").toString().contains("Not signed in this demo"));
        assertEquals("none", section("provenance").get("status"));
    }

    @Test
    void doesNotClaimHarnessApprovalOrAiVerdict() {
        Map<String, Object> passport = passportWith(name -> "set");
        assertEquals("not_recorded", ((Map<?, ?>) passport.get("approved_by")).get("status"));
        assertTrue(((Map<?, ?>) passport.get("approved_by")).get("detail").toString()
            .contains("lives on the pipeline execution"));
        assertEquals("not_available", ((Map<?, ?>) passport.get("ai_verdict")).get("status"));
        assertTrue(((Map<?, ?>) passport.get("ai_verdict")).get("detail").toString()
            .contains("not sent to this app"));
        assertEquals("external", ((Map<?, ?>) passport.get("sbom")).get("status"));
    }

    @Test
    void explainsWhereMetadataComesFrom() {
        assertTrue(passportWith(name -> null).get("metadata_source").toString()
            .contains("Deploy-time environment variables"));
        assertFalse(passportWith(name -> null).toString().contains("Harness signed"));
    }
}
