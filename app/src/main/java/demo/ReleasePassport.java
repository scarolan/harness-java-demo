package demo;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * What this running build can honestly say about itself. Release metadata is read from
 * deploy-time environment variables; anything not supplied is reported as unknown, not
 * filled in with a placeholder that would look like real evidence.
 *
 * Nothing in the pipeline signs the image, attaches provenance, or records an approval in
 * this app, so those fields stay explicit about what was and was not checked.
 */
public class ReleasePassport {
    private static final String LOCAL_BUILD = "unknown (not set at deploy time)";

    public static Map<String, Object> snapshot() {
        return snapshot(System::getenv);
    }

    static Map<String, Object> snapshot(Function<String, String> env) {
        Map<String, Object> passport = new LinkedHashMap<>();
        passport.put("service", "demo-app");
        passport.put("version", HostInfo.getVersion());
        passport.put("environment", value(env, "APP_ENVIRONMENT", LOCAL_BUILD));
        passport.put("image", value(env, "IMAGE", LOCAL_BUILD));
        passport.put("digest", value(env, "IMAGE_DIGEST", LOCAL_BUILD));
        passport.put("commit", value(env, "GIT_COMMIT", LOCAL_BUILD));
        passport.put("built_by", value(env, "BUILT_BY", LOCAL_BUILD));
        passport.put("hostname", HostInfo.getHostname());

        Map<String, Object> signature = new LinkedHashMap<>();
        signature.put("status", "unsigned");
        signature.put("signed", false);
        signature.put("verified", false);
        signature.put("detail", "Not signed in this demo. No pipeline step signs this image, "
            + "so there is no signature to verify; this app never reports a verified signature.");
        passport.put("signature", signature);

        Map<String, Object> provenance = new LinkedHashMap<>();
        provenance.put("status", "none");
        provenance.put("detail", "No provenance attestation is generated for this build.");
        passport.put("provenance", provenance);

        Map<String, Object> approvedBy = new LinkedHashMap<>();
        approvedBy.put("status", "not_recorded");
        approvedBy.put("detail", "This app receives no approval record. Any Harness production "
            + "approval lives on the pipeline execution and is not shown here.");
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
        sbom.put("detail", "The pipeline's Supply Chain stage publishes an SPDX SBOM to Harness. "
            + "It is not bundled with this app, and the app does not verify it.");
        passport.put("sbom", sbom);

        Map<String, Object> aiVerdict = new LinkedHashMap<>();
        aiVerdict.put("status", "not_available");
        aiVerdict.put("detail", "The AI Security Analyst verdict is a pipeline output. It is not "
            + "sent to this app, so the app has no verdict to report.");
        passport.put("ai_verdict", aiVerdict);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "Deploy-time environment variables: APP_VERSION, APP_ENVIRONMENT, "
            + "IMAGE, IMAGE_DIGEST, GIT_COMMIT, BUILT_BY, PIPELINE_RUN_ID, PIPELINE_RUN_URL, SBOM_NAME");
        passport.put("metadata_source", metadata.get("source"));
        return passport;
    }

    private static String value(Function<String, String> env, String name, String fallback) {
        String v = env.apply(name);
        return (v == null || v.isBlank()) ? fallback : v.trim();
    }
}
