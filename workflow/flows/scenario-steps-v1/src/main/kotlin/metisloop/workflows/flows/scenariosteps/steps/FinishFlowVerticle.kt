package metisloop.workflows.flows.scenariosteps.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariosteps.domain.*

class FinishFlowVerticle : StepNodeVerticle<ScenarioStepsAggregate, ScenarioStepsEvent>() {

    override fun onStep(aggregate: ScenarioStepsAggregate): List<ScenarioStepsEvent> = buildList {
        add(
            scenarioStepsEvent {
                this.flowCompleted =
                    ScenarioStepsEventKt.flowCompleted {
                        aggregate.generatedStepsList.forEach { aggregateStep ->
                            this.steps.add(
                                ScenarioStepsEventKt.step {
                                    this.name = aggregateStep.name
                                    this.description = aggregateStep.description
                                }
                            )
                        }
                    }
            }
        )
    }
}
