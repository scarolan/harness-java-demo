package pipeline

deny[msg] {
	stage := input.pipeline.stages[i].stage
	is_production_deployment(stage)
	not approval_precedes(i)
	msg := sprintf(
		"Stage '%s' deploys to production but no approval stage precedes it. Add an Approval stage before it.",
		[stage.name],
	)
}

is_production_deployment(stage) {
	stage.type == "Deployment"
	production_env(stage.spec.environment.environmentRef)
}

production_env(ref) {
	lower(ref) == "production"
}

production_env(ref) {
	lower(ref) == "prod"
}

approval_precedes(i) {
	some j
	input.pipeline.stages[j].stage.type == "Approval"
	j < i
}
