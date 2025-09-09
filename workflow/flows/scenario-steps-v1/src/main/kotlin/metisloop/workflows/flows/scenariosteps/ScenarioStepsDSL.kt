package metisloop.workflows.flows.scenariosteps

import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsInput
import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsInputKt.inputObjective
import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsInputKt.inputPersona
import metisloop.workflows.flows.scenariosteps.v1.scenarioStepsInput

fun buildInputPeronsa(traits: List<String>, description: String) = inputPersona {
    this.traits.addAll(traits)
    this.description = description
}

fun buildInputObjective(description: String, expectation: String) = inputObjective {
    this.expectation = expectation
    this.description = description
}

fun makeInput(
    persona: ScenarioStepsInput.InputPersona,
    objectives: ScenarioStepsInput.InputObjective,
) = scenarioStepsInput {
    this.persona = persona
    this.objective = objectives
}
