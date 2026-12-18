# Supply-chain evidence required before the Java demo can deploy.
# Evaluated explicitly by the pipeline's Policy step (Custom / On Step).
package java_demo_supply_chain

import rego.v1

deny contains msg if {
	not startswith(input.artifact.digest, "sha256:")
	msg := "The built image must have a sha256 digest."
}

deny contains msg if {
	not endswith(input.sbom.name, ".json")
	msg := "The Supply Chain stage must publish an SPDX JSON SBOM."
}

deny contains msg if {
	not input.source.commit
	msg := "The source commit is required for supply-chain traceability."
}

deny contains msg if {
	startswith(input.source.commit, "<+")
	msg := "The source commit expression did not resolve."
}
