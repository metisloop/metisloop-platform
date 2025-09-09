package metisloop.workflows.flows.scenariorunner

import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput.RegressionInput.RegressionInputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput.RegressionInput.RegressionInputObjective.RegressionInputStep
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.RegressionInputKt.RegressionInputObjectiveKt.regressionInputStep
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.RegressionInputKt.inputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.RegressionInputKt.regressionInputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.exploratoryInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputPersona
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.regressionInput
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerInput

fun buildInputPeronsa(traits: List<String>, description: String) = inputPersona {
    this.traits.addAll(traits)
    this.description = description
}

fun buildInputObjective(description: String, expectation: String) = inputObjective {
    this.validationTarget = expectation
    this.description = description
}

fun buildRegressionStep(id: String, name: String, description: String) = regressionInputStep {
    this.id = id
    this.name = name
    this.description = description
}

fun buildRegressionObjective(
    description: String,
    expectation: String,
    steps: List<RegressionInputStep>,
) = regressionInputObjective {
    this.objective = buildInputObjective(description, expectation)
    this.steps.addAll(steps)
}

fun makeRegressionInput(
    persona: ScenarioRunnerInput.InputPersona,
    objectives: List<RegressionInputObjective>,
) = scenarioRunnerInput {
    this.regressionInput = regressionInput {
        this.persona = persona
        this.objectives.addAll(objectives)
    }
}

fun makeExploratoryInput(
    persona: ScenarioRunnerInput.InputPersona,
    objectives: List<ScenarioRunnerInput.InputObjective>,
) = scenarioRunnerInput {
    this.exploratoryInput = exploratoryInput {
        this.persona = persona
        this.objectives.addAll(objectives)
    }
}
