package metisloop.workflows.flows.scenariosteps.steps

import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflows.flows.scenariosteps.domain.*

class StartFlowVerticle : StartNodeVerticle<ScenarioStepsInput, ScenarioStepsEvent>() {

    override fun onStart(input: ScenarioStepsInput): List<ScenarioStepsEvent> = buildList {
        add(
            scenarioStepsEvent {
                this.flowStarted =
                    ScenarioStepsEventKt.flowStarted {
                        this.requestId = input.requestId
                        this.objectiveDescription = input.objectiveDescription
                        this.validationTarget = input.validationTarget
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
