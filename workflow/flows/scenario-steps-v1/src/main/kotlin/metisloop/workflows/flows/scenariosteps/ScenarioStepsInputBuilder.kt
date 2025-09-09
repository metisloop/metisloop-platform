package metisloop.workflows.flows.scenariosteps

import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsInput
import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsInputKt.inputObjective
import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsInputKt.inputPersona
import metisloop.workflows.flows.scenariosteps.v1.scenarioStepsInput

class ScenarioStepsInputBuilder {

    private lateinit var inputPersona: ScenarioStepsInput.InputPersona
    private lateinit var inputObjective: ScenarioStepsInput.InputObjective

    fun setPeronsa(description: String, traits: List<String>): ScenarioStepsInputBuilder {
        this.inputPersona = inputPersona {
            this.traits.addAll(traits)
            this.description = description
        }
        return this
    }

    fun setObjective(description: String, expectation: String): ScenarioStepsInputBuilder {
        this.inputObjective = inputObjective {
            this.expectation = expectation
            this.description = description
        }
        return this
    }

    fun build() = scenarioStepsInput {
        this.persona = inputPersona
        this.objective = inputObjective
    }
}
