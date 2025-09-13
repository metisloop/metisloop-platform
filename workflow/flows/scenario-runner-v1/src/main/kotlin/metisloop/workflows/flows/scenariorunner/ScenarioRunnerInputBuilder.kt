package metisloop.workflows.flows.scenariorunner

import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput.RegressionInput.RegressionInputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.RegressionInputKt.RegressionInputObjectiveKt.regressionInputStep
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.RegressionInputKt.regressionInputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.exploratoryInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputPersona
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.regressionInput
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerInput

class ExploratoryInputBuilder {

    private lateinit var inputPersona: ScenarioRunnerInput.InputPersona
    private val exploratoryObjectives = mutableListOf<ScenarioRunnerInput.InputObjective>()
    private lateinit var initialUrl: String

    fun setPeronsa(description: String, traits: List<String>): ExploratoryInputBuilder {
        inputPersona = inputPersona {
            this.traits.addAll(traits)
            this.description = description
        }
        return this
    }

    fun setInitialUrl(url: String): ExploratoryInputBuilder {
        this.initialUrl = url
        return this
    }

    fun addObjective(
        id: String,
        description: String,
        expectation: String,
    ): ExploratoryInputBuilder {
        exploratoryObjectives.add(
            inputObjective {
                this.id = id
                this.expectation = expectation
                this.goal = description
            }
        )
        return this
    }

    fun build() = scenarioRunnerInput {
        this.exploratoryInput = exploratoryInput {
            this.persona = inputPersona
            this.objectives.addAll(exploratoryObjectives)
            this.initialUrl = this@ExploratoryInputBuilder.initialUrl
        }
    }
}

class RegressionInputBuilder {

    private lateinit var inputPersona: ScenarioRunnerInput.InputPersona
    private val idToObjective = mutableMapOf<String, RegressionInputObjective.Builder>()
    private lateinit var initialUrl: String

    fun setPeronsa(description: String, traits: List<String>): RegressionInputBuilder {
        inputPersona = inputPersona {
            this.traits.addAll(traits)
            this.description = description
        }
        return this
    }

    fun setInitialUrl(url: String): RegressionInputBuilder {
        this.initialUrl = url
        return this
    }

    fun addObjective(id: String, description: String, expectation: String): RegressionInputBuilder {
        idToObjective[id] =
            regressionInputObjective {
                    this.objective = inputObjective {
                        this.id = id
                        this.goal = description
                        this.expectation = expectation
                    }
                }
                .toBuilder()

        return this
    }

    fun addStep(
        objectiveId: String,
        stepId: String,
        name: String,
        description: String,
    ): RegressionInputBuilder {
        idToObjective[objectiveId]?.addSteps(
            regressionInputStep {
                this.id = stepId
                this.name = name
                this.description = description
            }
        )
        return this
    }

    fun build() = scenarioRunnerInput {
        this.regressionInput = regressionInput {
            this.persona = inputPersona
            this.objectives.addAll(idToObjective.values.map { it.build() })
            this.initialUrl = this@RegressionInputBuilder.initialUrl
        }
    }
}
