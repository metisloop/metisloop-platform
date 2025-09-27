package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStarted

class StartNextObjective(
    val browserAgentRunner: BrowserAgentRunner,
    private val nodeContext: NodeContext,
) : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        logInfo("Starting next objective")

        // Get objective details
        val currentObj = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveGoal = currentObj.goal
        val objectiveAssertion = currentObj.assertion

        // Start browser agent run for this objective
        val sessionId = aggregate.progressState.browserSessionId
        val prompt = nodeContext.modelTemplateResolver.resolveTemplate(
            "persona_run_objective.peb",
            mapOf(
                "objective" to objectiveGoal,
                "assertion" to objectiveAssertion,
            ),
        )

        browserAgentRunner.startRun(sessionId, prompt)

        add(
            scenarioRunnerEvent {
                this.objectiveStarted = objectiveStarted {
                    this.objectiveId = currentObj.id
                    this.objectiveGoal = objectiveGoal
                    this.objectiveAssertion = objectiveAssertion
                }
            }
        )
    }
}