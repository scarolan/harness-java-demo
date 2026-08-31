package pipeline

deny[msg] {
	has_deployment_stage
	not has_security_scan_stage
	msg := "Pipeline has deployment stages but no Security Scan stage (type: SecurityTests). Add a security scan before deploying."
}

has_deployment_stage {
	some i
	input.pipeline.stages[i].stage.type == "Deployment"
}

has_security_scan_stage {
	some i
	input.pipeline.stages[i].stage.type == "SecurityTests"
}
