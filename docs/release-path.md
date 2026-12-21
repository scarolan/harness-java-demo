# How a change ships

Every merge to `main` runs `java_demo`. Each gate below runs on every release.

1. **Build and Test.** Maven build, unit tests, JaCoCo coverage, the image
   pushed to Harness Artifact Registry, and a Trivy scan of it. A critical CVE
   fails the run here.
2. **Security Scans**, in parallel with **Supply Chain**:
    - Semgrep (code) and Grype (dependencies). Findings from all three scanners
      are grouped and deduplicated in the Vulnerabilities tab.
    - Syft SBOM, attested with cosign, and signed SLSA provenance.
3. **Sign and Verify Release.** The image digest is signed with cosign, and the
   signature and provenance are verified before dev.
4. **Deploy to Dev.** A native Kubernetes canary. Prometheus and AI Verify run in
   parallel against the canary's real error ratio; a failed verification rolls
   the canary back. The workbench's canary panel shows the phase live. Then a
   chaos probe checks the service survives a pod loss.
5. **Approve for Production.** A person approves. An account policy blocks any
   pipeline that deploys to prod without this stage.
6. **Verify Release for Prod**, then **Deploy to Prod.** The release passport at
   `/api/release-passport` shows the digest, commit, and the verified signature
   and provenance.
