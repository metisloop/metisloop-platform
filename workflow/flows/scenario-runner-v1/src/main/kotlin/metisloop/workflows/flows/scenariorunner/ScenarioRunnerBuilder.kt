package metisloop.workflows.flows.scenariorunner

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflows.flows.scenariorunner.steps.ScenarioRunnerCommands
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioType

class ScenarioRunnerBuilder(nodeContext: NodeContext) :
    FlowBuilder<ScenarioRunnerInput, ScenarioRunnerAggregate, ScenarioRunnerEvent> {

    private val commands = ScenarioRunnerCommands(nodeContext)

    override fun name() = FlowName.SCENARIO_RUNNER_V1

    override fun build() =
        buildFlow()
            .start("start-scenario-runner") { commands.startScenarioRunner() }
            .step("create-browser-session") { commands.createBrowserSession() }
            .whileTrue({ it.hasMoreObjectivesToProcess() }) { objLoop ->
                objLoop.step("start-objective") { commands.startObjective() }
                objLoop.route({ it.isExploratory() }) { route ->
                    route.step("generate-exploratory-steps") { commands.generateExploratorySteps() }
                }
                objLoop.route({ it.isRegression() }) { route ->
                    route.step("publish-regression-steps") { commands.publishRegressionSteps() }
                }

                objLoop.whileTrue({ it.hasMoreStepsInCurrentObjective() }) { stepLoop ->
                    stepLoop.step("start-step") { commands.startStep() }
                    stepLoop.step("run-browser-agent") { commands.runBrowserAgent() }
                    stepLoop.step("complete-step") { commands.completeStep() }
                }

                objLoop.step("complete-objective") { commands.completeObjective() }
            }
            .step("stop-browser-session") { commands.stopBrowserSession() }
            .onError("handle-error") { commands.handleScenarioError() }
            .finish("finish-scenario-runner") { commands.finishScenarioRunner() }
            .build()
}

internal fun ScenarioRunnerAggregate.hasMoreObjectivesToProcess(): Boolean =
    currentObjectiveIndex < totalObjectives

internal fun ScenarioRunnerAggregate.hasMoreStepsInCurrentObjective(): Boolean {
    getCurrentObjective() ?: return false
    val currentObjectiveStatus = getCurrentObjectiveStatus() ?: return false

    return if (isRegression()) {
        // For regression, steps come from the objective itself
        currentObjectiveStatus.stepsList.any { !it.executed }
    } else {
        // For exploratory, steps are generated and stored in status
        currentObjectiveStatus.stepsList.any { !it.executed }
    }
}

internal fun ScenarioRunnerAggregate.getCurrentObjective():
    ScenarioRunnerAggregate.ScenarioObjective? =
    if (currentObjectiveIndex < objectivesCount) objectivesList[currentObjectiveIndex] else null

internal fun ScenarioRunnerAggregate.getCurrentObjectiveStatus():
    ScenarioRunnerAggregate.ObjectiveStatus? =
    if (currentObjectiveIndex < objectiveStatusesCount) objectiveStatusesList[currentObjectiveIndex]
    else null

internal fun ScenarioRunnerAggregate.isExploratory(): Boolean {
    return scenarioType == ScenarioType.EXPLORATORY
}

internal fun ScenarioRunnerAggregate.isRegression(): Boolean {
    return scenarioType == ScenarioType.REGRESSION
}
