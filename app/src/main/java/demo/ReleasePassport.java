package demo;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * What this running build can honestly say about itself. Release metadata is read from
 * deploy-time environment variables that the pipeline sets through the Helm values override;
 * anything not supplied is reported as unknown, not filled in with a placeholder that would
 * look like real evidence.
 *
 * The app cannot check a signature itself. It reports a signature or provenance as verified
 * only when the pipeline's verification step for this exact image digest reported SUCCEEDED.
 */
public class ReleasePassport {
    private static final String LOCAL_BUILD = "unknown (not set at deploy time)";
    private static final String STEP_SUCCEEDED = "SUCCEEDED";

    public static Map<String, Object> snapshot() {
        return snapshot(System::getenv);
    }

    static Map<String, Object> snapshot(Function<String, String> env) {
        String digest = value(env, "IMAGE_DIGEST", null);
        boolean digestKnown = digest != null && digest.startsWith("sha256:");

        Map<String, Object> passport = new LinkedHashMap<>();
        passport.put("service", "demo-app");
        passport.put("version", HostInfo.getVersion());
        passport.put("environment", value(env, "APP_ENVIRONMENT", LOCAL_BUILD));
        passport.put("image", value(env, "IMAGE", LOCAL_BUILD));
        passport.put("digest", digest == null ? LOCAL_BUILD : digest);
        passport.put("commit", value(env, "GIT_COMMIT", LOCAL_BUILD));
        passport.put("built_by", value(env, "BUILT_BY", LOCAL_BUILD));
        passport.put("hostname", HostInfo.getHostname());

        String signatureResult = value(env, "SIGNATURE_VERIFICATION", null);
        boolean signatureVerified = digestKnown && STEP_SUCCEEDED.equalsIgnoreCase(signatureResult);
        Map<String, Object> signature = new LinkedHashMap<>();
        signature.put("status", verificationStatus(signatureResult, signatureVerified));
        signature.put("signed", signatureVerified);
        signature.put("verified", signatureVerified);
        signature.put("detail", signatureVerified
            ? "Cosign signature for " + digest + " was verified with org.cosign_public_key by the "
                + "pipeline's Verify signature step before this deploy."
            : verificationDetail("signature", signatureResult, digestKnown));
        passport.put("signature", signature);

        String provenanceResult = value(env, "PROVENANCE_VERIFICATION", null);
        boolean provenanceVerified = digestKnown && STEP_SUCCEEDED.equalsIgnoreCase(provenanceResult);
        Map<String, Object> provenance = new LinkedHashMap<>();
        provenance.put("status", verificationStatus(provenanceResult, provenanceVerified));
        provenance.put("verified", provenanceVerified);
        provenance.put("detail", provenanceVerified
            ? "SLSA provenance for " + digest + " was verified with org.cosign_public_key by the "
                + "pipeline's Verify SLSA provenance step before this deploy."
            : verificationDetail("SLSA provenance", provenanceResult, digestKnown));
        passport.put("provenance", provenance);

        String approver = value(env, "APPROVED_BY", null);
        Map<String, Object> approvedBy = new LinkedHashMap<>();
        approvedBy.put("status", approver == null ? "not_recorded" : "approved");
        approvedBy.put("by", approver);
        approvedBy.put("detail", approver == null
            ? "No approval record was supplied at deploy time. Dev deploys run before the "
                + "production approval gate."
            : "Production promotion was approved in the Harness approval stage by " + approver + ".");
        passport.put("approved_by", approvedBy);

        Map<String, Object> pipelineRun = new LinkedHashMap<>();
        pipelineRun.put("id", value(env, "PIPELINE_RUN_ID", null));
        pipelineRun.put("url", value(env, "PIPELINE_RUN_URL", null));
        pipelineRun.put("detail", "Pipeline run metadata is optional and is supplied at deploy time, "
            + "not discovered by the app.");
        passport.put("pipeline_run", pipelineRun);

        Map<String, Object> sbom = new LinkedHashMap<>();
        sbom.put("status", "external");
        sbom.put("name", value(env, "SBOM_NAME", null));
        sbom.put("detail", "The pipeline's Supply Chain stage publishes an SPDX SBOM to Harness "
            + "with a cosign attestation. It is not bundled with this app, and the app does not verify it.");
        passport.put("sbom", sbom);

        String verdict = value(env, "AI_VERDICT", null);
        Map<String, Object> aiVerdict = new LinkedHashMap<>();
        aiVerdict.put("status", verdict == null ? "not_available" : "reported");
        aiVerdict.put("verdict", verdict);
        aiVerdict.put("findings_count", value(env, "AI_FINDINGS_COUNT", null));
        aiVerdict.put("detail", verdict == null
            ? "No AI Security Analyst verdict was supplied at deploy time."
            : "The AI Security Analyst stage returned " + verdict + " for this build's SAST findings.");
        passport.put("ai_verdict", aiVerdict);

        passport.put("metadata_source", "Deploy-time environment variables: APP_VERSION, "
            + "APP_ENVIRONMENT, IMAGE, IMAGE_DIGEST, GIT_COMMIT, BUILT_BY, SIGNATURE_VERIFICATION, "
            + "PROVENANCE_VERIFICATION, APPROVED_BY, PIPELINE_RUN_ID, PIPELINE_RUN_URL, SBOM_NAME, "
            + "AI_VERDICT, AI_FINDINGS_COUNT");
        return passport;
    }

    private static String verificationStatus(String result, boolean verified) {
        if (verified) {
            return "verified";
        }
        return result == null ? "not_reported" : "not_verified";
    }

    private static String verificationDetail(String what, String result, boolean digestKnown) {
        if (result == null) {
            return "No " + what + " verification result was supplied at deploy time, so this app "
                + "does not report a verified " + what + ".";
        }
        if (!digestKnown) {
            return "The pipeline reported " + what + " verification " + result + ", but no sha256 "
                + "image digest was supplied, so this app does not report it as verified.";
        }
        return "The pipeline's " + what + " verification step reported " + result + ", not "
            + STEP_SUCCEEDED + ".";
    }

    private static String value(Function<String, String> env, String name, String fallback) {
        String v = env.apply(name);
        if (v == null || v.isBlank()) {
            return fallback;
        }
        v = v.trim();
        // Harness leaves an unresolved expression as "null" or as the literal <+...> text
        return (v.equals("null") || v.contains("<+")) ? fallback : v;
    }
}
