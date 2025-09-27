package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveCompleted

class CompleteObjective(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val currentObj = aggregate.getCurrentObjective()
        logInfo("Completing objective: ${currentObj?.id}")

        return if (currentObj != null) {
            listOf(
                scenarioRunnerEvent {
                    objectiveCompleted = objectiveCompleted {
                        objectiveId = currentObj.id
                        objectiveGoal = currentObj.goal
                        objectiveAssertion = currentObj.assertion
                        overallPassed = true // TODO: determine actual pass/fail status
                        totalSteps = aggregate.progressState.currentStepIndex
                        passedSteps =
                            aggregate.progressState
                                .currentStepIndex // TODO: track actual passed steps
                    }
                }
            )
        } else {
            logWarn("No current objective to complete")
            emptyList()
        }
    }
}
