package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStarted
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerEvent

class StartObjective(
    private val objectiveRunner: ObjectiveRunner,
    private val nodeContext: NodeContext,
) : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Get objective details
        val currentObj = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveGoal = currentObj.goal
        val objectiveAssertion = currentObj.assertion

        // Start the objective
        add(
            scenarioRunnerEvent {
                this.objectiveStarted = objectiveStarted {
                    this.objectiveId = currentObj.id
                    this.objectiveGoal = objectiveGoal
                    this.objectiveAssertion = objectiveAssertion
                }
            }
        )

        // Start the browser agent run
        logInfo("Starting browser agent run for current objective")
        val sessionId = aggregate.progressState.browserSessionId

        val prompt =
            nodeContext.modelTemplateResolver.resolveTemplate(
                "persona_run_objective.peb",
                mapOf("objective" to currentObj.goal, "assertion" to currentObj.assertion),
            )

        objectiveRunner.startRun(sessionId, prompt)
    }
}
