package metisloop.workflows.flows.regressionsteps.commands

import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflows.flows.regressionsteps.v1.*

class StartRegressionSteps : StartNodeVerticle<RegressionStepsInput, RegressionStepsEvent>() {

    override fun onStart(input: RegressionStepsInput): List<RegressionStepsEvent> = buildList {
        add(
            regressionStepsEvent {
                this.flowStarted =
                    RegressionStepsEventKt.flowStarted {
                        this.objectiveGoal = input.objective.goal
                        this.objectiveAssertion = input.objective.expectation
                        this.persona =
                            RegressionStepsEventKt.persona {
                                this.description = input.persona.description
                                this.traits.addAll(input.persona.traitsList)
                            }
                    }
            }
        )
    }
}
