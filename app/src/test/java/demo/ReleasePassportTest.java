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

    private static final String DIGEST = "sha256:" + "a".repeat(64);

    private static Map<String, Object> verifiedRelease(String signature, String provenance, String digest) {
        Map<String, String> vars = new java.util.HashMap<>();
        vars.put("IMAGE_DIGEST", digest);
        vars.put("SIGNATURE_VERIFICATION", signature);
        vars.put("PROVENANCE_VERIFICATION", provenance);
        return passportWith(vars::get);
    }

    @Test
    void missingVerificationResultsAreNotReportedAndNeverVerified() {
        Map<?, ?> signature = section("signature");
        assertEquals("not_reported", signature.get("status"));
        assertEquals(false, signature.get("signed"));
        assertEquals(false, signature.get("verified"));
        assertTrue(signature.get("detail").toString().contains("does not report a verified signature"));
        assertEquals("not_reported", section("provenance").get("status"));
        assertEquals(false, section("provenance").get("verified"));
    }

    @Test
    void reportsVerifiedOnlyWhenPipelineStepsSucceededForADigest() {
        Map<String, Object> passport = verifiedRelease("SUCCEEDED", "Succeeded", DIGEST);
        Map<?, ?> signature = (Map<?, ?>) passport.get("signature");
        Map<?, ?> provenance = (Map<?, ?>) passport.get("provenance");
        assertEquals("verified", signature.get("status"));
        assertEquals(true, signature.get("signed"));
        assertEquals(true, signature.get("verified"));
        assertTrue(signature.get("detail").toString().contains(DIGEST));
        assertTrue(signature.get("detail").toString().contains("org.cosign_public_key"));
        assertEquals("verified", provenance.get("status"));
        assertEquals(true, provenance.get("verified"));
        assertTrue(provenance.get("detail").toString().contains("SLSA provenance for " + DIGEST));
    }

    @Test
    void failedOrDigestlessVerificationIsNotVerified() {
        Map<String, Object> failed = verifiedRelease("FAILED", "SUCCEEDED", DIGEST);
        assertEquals("not_verified", ((Map<?, ?>) failed.get("signature")).get("status"));
        assertEquals(false, ((Map<?, ?>) failed.get("signature")).get("verified"));
        assertTrue(((Map<?, ?>) failed.get("signature")).get("detail").toString().contains("FAILED"));
        assertEquals("verified", ((Map<?, ?>) failed.get("provenance")).get("status"));

        for (String digest : new String[] {null, "build-79", "<+artifact.digest>"}) {
            Map<String, Object> passport = verifiedRelease("SUCCEEDED", "SUCCEEDED", digest);
            for (String field : List.of("signature", "provenance")) {
                Map<?, ?> section = (Map<?, ?>) passport.get(field);
                assertEquals("not_verified", section.get("status"), field + " with digest " + digest);
                assertEquals(false, section.get("verified"));
                assertTrue(section.get("detail").toString().contains("no sha256 image digest"));
            }
        }
    }

    @Test
    void unresolvedHarnessExpressionsAreTreatedAsMissing() {
        Map<String, String> vars = Map.of(
            "APPROVED_BY", "null",
            "AI_VERDICT", "<+pipeline.stages.ai_security_analyst.spec.execution.steps.publish_verdict.output.outputVariables.VERDICT>",
            "GIT_COMMIT", "null",
            "SIGNATURE_VERIFICATION", "<+pipeline.stages.verify_release_dev.status>");
        Map<String, Object> passport = passportWith(vars::get);
        assertEquals("not_recorded", ((Map<?, ?>) passport.get("approved_by")).get("status"));
        assertNull(((Map<?, ?>) passport.get("approved_by")).get("by"));
        assertEquals("not_available", ((Map<?, ?>) passport.get("ai_verdict")).get("status"));
        assertEquals(UNKNOWN, passport.get("commit"));
        assertEquals("not_reported", ((Map<?, ?>) passport.get("signature")).get("status"));
    }

    @Test
    void withoutReleaseMetadataDoesNotClaimApprovalOrAiVerdict() {
        Map<String, Object> passport = passportWith(name -> null);
        assertEquals("not_recorded", ((Map<?, ?>) passport.get("approved_by")).get("status"));
        assertNull(((Map<?, ?>) passport.get("approved_by")).get("by"));
        assertEquals("not_available", ((Map<?, ?>) passport.get("ai_verdict")).get("status"));
        assertNull(((Map<?, ?>) passport.get("ai_verdict")).get("verdict"));
        assertEquals("external", ((Map<?, ?>) passport.get("sbom")).get("status"));
    }

    @Test
    void reportsApprovalAndAiVerdictSuppliedByThePipeline() {
        Map<String, String> vars = Map.of(
            "APPROVED_BY", "Sean Carolan (sean.carolan@dev.harness.io)",
            "AI_VERDICT", "WARN",
            "AI_FINDINGS_COUNT", "4");
        Map<String, Object> passport = passportWith(vars::get);
        Map<?, ?> approval = (Map<?, ?>) passport.get("approved_by");
        Map<?, ?> verdict = (Map<?, ?>) passport.get("ai_verdict");
        assertEquals("approved", approval.get("status"));
        assertEquals("Sean Carolan (sean.carolan@dev.harness.io)", approval.get("by"));
        assertEquals("reported", verdict.get("status"));
        assertEquals("WARN", verdict.get("verdict"));
        assertEquals("4", verdict.get("findings_count"));
    }

    @Test
    void explainsWhereMetadataComesFrom() {
        assertTrue(passportWith(name -> null).get("metadata_source").toString()
            .contains("Deploy-time environment variables"));
        for (String name : List.of("SIGNATURE_VERIFICATION", "PROVENANCE_VERIFICATION", "APPROVED_BY",
                "AI_VERDICT", "AI_FINDINGS_COUNT", "SBOM_NAME", "PIPELINE_RUN_URL")) {
            assertTrue(passportWith(n -> null).get("metadata_source").toString().contains(name), name);
        }
        assertFalse(passportWith(name -> null).toString().contains("Harness signed"));
    }
}
