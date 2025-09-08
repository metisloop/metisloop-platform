package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflows.flows.scenariorunner.domain.*
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.flowStarted

class InitializeScenarioRunner : StartNodeVerticle<ScenarioRunnerInput, ScenarioRunnerEvent>() {

    override fun onStart(input: ScenarioRunnerInput): List<ScenarioRunnerEvent> = buildList {
        add(
            scenarioRunnerEvent {
                this.flowStarted = flowStarted {
                    if (input.hasRegressionInput()) {
                        addRegressionInput(input.regressionInput)
                    }
                    if (input.hasExploratoryInput()) {
                        addExploratoryInput(input.exploratoryInput)
                    }
                }
            }
        )
    }

    private fun ScenarioRunnerEventKt.FlowStartedKt.Dsl.addExploratoryInput(
        exploratoryInput: ScenarioRunnerInput.ExploratoryInput
    ) {
        exploratoryInput.objectivesList.forEach { inputObj ->
            this.objectives.add(
                ScenarioRunnerEventKt.scenarioObjective {
                    this.id = inputObj.id
                    this.description = inputObj.description
                    this.validationTarget = inputObj.validationTarget
                    // No steps for exploratory - they will be generated
                }
            )
        }
        this.persona =
            ScenarioRunnerEventKt.runnerPersona {
                this.description = exploratoryInput.persona.description
                this.traits.addAll(exploratoryInput.persona.traitsList)
            }
    }

    private fun ScenarioRunnerEventKt.FlowStartedKt.Dsl.addRegressionInput(
        regressionInput: ScenarioRunnerInput.RegressionInput
    ) {
        regressionInput.objectivesList.forEach { regressionObj ->
            this.objectives.add(
                ScenarioRunnerEventKt.scenarioObjective {
                    this.id = regressionObj.objective.id
                    this.description = regressionObj.objective.description
                    this.validationTarget = regressionObj.objective.validationTarget
                    regressionObj.stepsList.forEach { inputStep ->
                        this.steps.add(
                            ScenarioRunnerEventKt.step {
                                this.name = inputStep.name
                                this.description = inputStep.description
                            }
                        )
                    }
                }
            )
        }
        this.persona =
            ScenarioRunnerEventKt.runnerPersona {
                this.description = regressionInput.persona.description
                this.traits.addAll(regressionInput.persona.traitsList)
            }
    }
}
