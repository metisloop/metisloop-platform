package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.*
import metisloop.workflows.flows.scenariorunner.model.*
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.stepPrepared

class PublishRegressionSteps : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Only publish steps for regression scenarios
        if (!aggregate.isRegression()) return emptyList()

        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveId = currentObjective.id

        currentObjective.stepsList.forEachIndexed { index, step ->
            add(
                scenarioRunnerEvent {
                    this.stepPrepared = stepPrepared {
                        this.objectiveId = objectiveId
                        this.stepId = step.id
                        this.stepNumber = index + 1
                        this.generatedStep =
                            ScenarioRunnerEventKt.step {
                                this.id = step.id
                                this.name = step.name
                                this.description = step.description
                                this.stepNumber = index + 1
                            }
                    }
                }
            )
        }
    }
}
