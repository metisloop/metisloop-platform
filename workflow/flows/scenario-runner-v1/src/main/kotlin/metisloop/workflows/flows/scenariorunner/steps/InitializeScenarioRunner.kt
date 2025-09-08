package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflows.flows.scenariorunner.domain.*
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.exploratoryScenarioStarted
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.regressionScenarioStarted
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.scenarioObjective
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.step

class InitializeScenarioRunner : StartNodeVerticle<ScenarioRunnerInput, ScenarioRunnerEvent>() {

    override fun onStart(input: ScenarioRunnerInput): List<ScenarioRunnerEvent> = buildList {
        when {
            input.hasRegressionInput() -> {
                val (objectives, persona) = input.extractRegressionInputs()
                add(
                    scenarioRunnerEvent {
                        regressionScenarioStarted = regressionScenarioStarted {
                            this.persona = persona
                            this.objectives.addAll(objectives)
                        }
                    }
                )
            }
            input.hasExploratoryInput() -> {
                val (objectives, persona) = input.extractExploratoryInputs()
                add(
                    scenarioRunnerEvent {
                        exploratoryScenarioStarted = exploratoryScenarioStarted {
                            this.persona = persona
                            this.objectives.addAll(objectives)
                        }
                    }
                )
            }
            else -> error("Either regressionInput or exploratoryInput must be provided")
        }
    }

    private fun ScenarioRunnerInput.extractRegressionInputs():
        Pair<List<ScenarioRunnerEvent.ScenarioObjective>, ScenarioRunnerEvent.ScenarioPersona> =
        regressionInput.let {
            createRegressionObjectives(it.objectivesList) to createPersona(it.persona)
        }

    private fun ScenarioRunnerInput.extractExploratoryInputs():
        Pair<List<ScenarioRunnerEvent.ScenarioObjective>, ScenarioRunnerEvent.ScenarioPersona> =
        exploratoryInput.let {
            createExploratoryObjectives(it.objectivesList) to createPersona(it.persona)
        }

    private fun createExploratoryObjectives(objectives: List<ScenarioRunnerInput.Objective>) =
        objectives.map { inputObj ->
            scenarioObjective {
                this.id = inputObj.id
                this.description = inputObj.description
                this.validationTarget = inputObj.validationTarget
                // No steps for exploratory - they will be generated
            }
        }

    private fun createRegressionObjectives(
        objectives: List<ScenarioRunnerInput.RegressionInput.RegressionObjective>
    ) =
        objectives.map { regressionObj ->
            scenarioObjective {
                this.id = regressionObj.objective.id
                this.description = regressionObj.objective.description
                this.validationTarget = regressionObj.objective.validationTarget
                // Include steps for RegressionScenarioStarted event - they will be stored
                // separately in aggregate
                regressionObj.stepsList.forEach { inputStep ->
                    this.steps.add(
                        step {
                            this.id = inputStep.id
                            this.name = inputStep.name
                            this.description = inputStep.description
                        }
                    )
                }
            }
        }

    private fun createPersona(
        persona: ScenarioRunnerInput.ScenarioPersona
    ): ScenarioRunnerEvent.ScenarioPersona =
        ScenarioRunnerEventKt.scenarioPersona {
            this.description = persona.description
            this.traits.addAll(persona.traitsList)
        }
}
