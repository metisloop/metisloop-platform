package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.flows.shared.NodeContext

class ScenarioRunnerCommands(private val nodeContext: NodeContext) {

    fun startScenarioRunner() = StartScenarioRunner(nodeContext)

    fun finishScenarioRunner() = FinishScenarioRunner(nodeContext)

    fun handleScenarioError() = HandleScenarioError(nodeContext)

    fun startNextObjective() = StartNextObjective(nodeContext)

    fun processCurrentObjective() = ProcessCurrentObjective(nodeContext)

    fun passScenario() = PassScenario(nodeContext)

    fun failScenario() = FailScenario(nodeContext)

    fun generateScenarioThinking() = GenerateScenarioThinking(nodeContext)

    fun generateObjectiveThinking() = GenerateObjectiveThinking(nodeContext)

    fun generateObjectiveStepThinking() = GenerateObjectiveStepThinking(nodeContext)
}
