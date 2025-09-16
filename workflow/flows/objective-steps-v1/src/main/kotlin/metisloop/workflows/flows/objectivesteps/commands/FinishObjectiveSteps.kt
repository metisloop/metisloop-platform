package metisloop.workflows.flows.objectivesteps.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.objectivesteps.v1.*

class FinishObjectiveSteps : StepNodeVerticle<ObjectiveStepsAggregate, ObjectiveStepsEvent>() {

    override fun onStep(aggregate: ObjectiveStepsAggregate): List<ObjectiveStepsEvent> = buildList {
        add(
            objectiveStepsEvent {
                this.flowCompleted =
                    ObjectiveStepsEventKt.flowCompleted {
                        aggregate.generatedStepsList.forEach { aggregateStep ->
                            this.steps.add(
                                ObjectiveStepsEventKt.step {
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
