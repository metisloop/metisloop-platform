package metisloop.workflows.flows.scenariorunner

import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput.RegressionInput.RegressionObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput.RegressionInput.RegressionObjective.RegressionStep
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.RegressionInputKt.RegressionObjectiveKt.regressionStep
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.RegressionInputKt.objective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.RegressionInputKt.regressionObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.exploratoryInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.regressionInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.scenarioPersona
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerInput

fun buildInputPeronsa(traits: List<String>, description: String) = scenarioPersona {
    this.traits.addAll(traits)
    this.description = description
}

fun buildInputObjective(description: String, expectation: String) = objective {
    this.validationTarget = expectation
    this.description = description
}

fun buildRegressionStep(id: String, name: String, description: String) = regressionStep {
    this.id = id
    this.name = name
    this.description = description
}

fun buildRegressionObjective(
    description: String,
    expectation: String,
    steps: List<RegressionStep>,
) = regressionObjective {
    this.objective = buildInputObjective(description, expectation)
    this.steps.addAll(steps)
}

fun makeRegressionInput(
    persona: ScenarioRunnerInput.ScenarioPersona,
    objectives: List<RegressionObjective>,
) = scenarioRunnerInput {
    this.regressionInput = regressionInput {
        this.persona = persona
        this.objectives.addAll(objectives)
    }
}

fun makeExploratoryInput(
    persona: ScenarioRunnerInput.ScenarioPersona,
    objectives: List<ScenarioRunnerInput.Objective>,
) = scenarioRunnerInput {
    this.exploratoryInput = exploratoryInput {
        this.persona = persona
        this.objectives.addAll(objectives)
    }
}
