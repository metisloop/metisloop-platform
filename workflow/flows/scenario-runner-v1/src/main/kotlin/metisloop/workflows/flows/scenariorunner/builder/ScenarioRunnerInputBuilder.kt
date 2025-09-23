package metisloop.workflows.flows.scenariorunner.builder

import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.exploratoryInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputPersona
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

    fun addObjective(id: String, description: String, assertion: String): ExploratoryInputBuilder {
        exploratoryObjectives.add(
            inputObjective {
                this.id = id
                this.assertion = assertion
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
