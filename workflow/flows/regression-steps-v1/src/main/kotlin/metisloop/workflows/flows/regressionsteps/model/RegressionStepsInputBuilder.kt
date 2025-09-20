package metisloop.workflows.flows.regressionsteps.model

import metisloop.workflows.flows.regressionsteps.v1.RegressionStepsInput
import metisloop.workflows.flows.regressionsteps.v1.RegressionStepsInputKt.inputObjective
import metisloop.workflows.flows.regressionsteps.v1.RegressionStepsInputKt.inputPersona
import metisloop.workflows.flows.regressionsteps.v1.regressionStepsInput

class RegressionStepsInputBuilder {

    private lateinit var inputPersona: RegressionStepsInput.InputPersona
    private lateinit var inputObjective: RegressionStepsInput.InputObjective

    fun setPeronsa(description: String, traits: List<String>): RegressionStepsInputBuilder {
        this.inputPersona = inputPersona {
            this.traits.addAll(traits)
            this.description = description
        }
        return this
    }

    fun setObjective(goal: String, expectation: String): RegressionStepsInputBuilder {
        this.inputObjective = inputObjective {
            this.expectation = expectation
            this.goal = goal
        }
        return this
    }

    fun build() = regressionStepsInput {
        this.persona = inputPersona
        this.objective = inputObjective
    }
}
