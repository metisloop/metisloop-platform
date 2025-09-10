package metisloop.workflows.flows.scenariosteps.steps

import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflows.flows.scenariosteps.v1.*

class StartScenarioSteps : StartNodeVerticle<ScenarioStepsInput, ScenarioStepsEvent>() {

    override fun onStart(input: ScenarioStepsInput): List<ScenarioStepsEvent> = buildList {
        add(
            scenarioStepsEvent {
                this.flowStarted =
                    ScenarioStepsEventKt.flowStarted {
                        this.objectiveDescription = input.objective.description
                        this.validationTarget = input.objective.expectation
                        this.persona =
                            ScenarioStepsEventKt.persona {
                                this.description = input.persona.description
                                this.traits.addAll(input.persona.traitsList)
                            }
                    }
            }
        )
    }
}
