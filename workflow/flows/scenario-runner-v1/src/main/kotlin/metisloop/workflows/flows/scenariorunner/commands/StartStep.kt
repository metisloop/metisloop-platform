package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.*
import metisloop.workflows.flows.scenariorunner.model.*
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.stepStarted

class StartStep : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjectiveId = aggregate.getCurrentObjectiveId() ?: return emptyList()
        val currentStepIndex = aggregate.progressState.currentStepIndex

        // Get the current step
        val currentStep = aggregate.getCurrentStepData() ?: return emptyList()

        add(
            scenarioRunnerEvent {
                this.stepStarted = stepStarted {
                    this.objectiveId = currentObjectiveId
                    this.stepId = currentStep.id
                    this.stepNumber = currentStep.stepNumber
                }
            }
        )
    }
}
