package metisloop.workflows.flows.objectivesteps.commands

import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflows.flows.objectivesteps.v1.*

class StartObjectiveSteps : StartNodeVerticle<ObjectiveStepsInput, ObjectiveStepsEvent>() {

    override fun onStart(input: ObjectiveStepsInput): List<ObjectiveStepsEvent> = buildList {
        add(
            objectiveStepsEvent {
                this.flowStarted =
                    ObjectiveStepsEventKt.flowStarted {
                        this.objectiveGoal = input.objective.goal
                        this.validationTarget = input.objective.expectation
                        this.persona =
                            ObjectiveStepsEventKt.persona {
                                this.description = input.persona.description
                                this.traits.addAll(input.persona.traitsList)
                            }
                    }
            }
        )
    }
}
