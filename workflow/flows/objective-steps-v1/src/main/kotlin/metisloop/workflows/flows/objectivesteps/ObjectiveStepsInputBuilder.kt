package metisloop.workflows.flows.objectivesteps

import metisloop.workflows.flows.objectivesteps.v1.ObjectiveStepsInput
import metisloop.workflows.flows.objectivesteps.v1.ObjectiveStepsInputKt.inputObjective
import metisloop.workflows.flows.objectivesteps.v1.ObjectiveStepsInputKt.inputPersona
import metisloop.workflows.flows.objectivesteps.v1.objectiveStepsInput

class ObjectiveStepsInputBuilder {

    private lateinit var inputPersona: ObjectiveStepsInput.InputPersona
    private lateinit var inputObjective: ObjectiveStepsInput.InputObjective

    fun setPeronsa(description: String, traits: List<String>): ObjectiveStepsInputBuilder {
        this.inputPersona = inputPersona {
            this.traits.addAll(traits)
            this.description = description
        }
        return this
    }

    fun setObjective(goal: String, expectation: String): ObjectiveStepsInputBuilder {
        this.inputObjective = inputObjective {
            this.expectation = expectation
            this.goal = goal
        }
        return this
    }

    fun build() = objectiveStepsInput {
        this.persona = inputPersona
        this.objective = inputObjective
    }
}
