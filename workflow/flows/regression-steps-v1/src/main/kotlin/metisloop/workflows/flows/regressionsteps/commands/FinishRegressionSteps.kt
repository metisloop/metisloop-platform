package metisloop.workflows.flows.regressionsteps.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.regressionsteps.v1.*

class FinishRegressionSteps : StepNodeVerticle<RegressionStepsAggregate, RegressionStepsEvent>() {

    override fun onStep(aggregate: RegressionStepsAggregate): List<RegressionStepsEvent> =
        buildList {
            add(
                regressionStepsEvent {
                    this.flowCompleted =
                        RegressionStepsEventKt.flowCompleted {
                            aggregate.generatedStepsList.forEach { aggregateStep ->
                                this.steps.add(
                                    RegressionStepsEventKt.step {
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
