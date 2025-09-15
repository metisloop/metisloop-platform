package metisloop.workflows.flows.scenariorunner

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflows.flows.scenariorunner.steps.ScenarioRunnerSteps
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioType

class ScenarioRunnerBuilder(nodeContext: NodeContext) :
    FlowBuilder<ScenarioRunnerInput, ScenarioRunnerAggregate, ScenarioRunnerEvent> {

    private val steps = ScenarioRunnerSteps(nodeContext)

    override fun name() = FlowName.SCENARIO_RUNNER_V1

    override fun build() =
        buildFlow()
            .start("start-scenario-runner") { steps.startScenarioRunner() }
            .step("create-browser-session") { steps.createBrowserSession() }
            .whileTrue({ it.hasMoreObjectivesToProcess() }) { objLoop ->
                objLoop.step("start-objective") { steps.startObjective() }
                objLoop.route({ it.isExploratory() }) { route ->
                    route.step("generate-exploratory-steps") { steps.generateExploratorySteps() }
                }
                objLoop.route({ it.isRegression() }) { route ->
                    route.step("publish-regression-steps") { steps.publishRegressionSteps() }
                }

                objLoop.whileTrue({ it.hasMoreStepsInCurrentObjective() }) { stepLoop ->
                    stepLoop.step("start-scenario-step") { steps.startScenarioStep() }
                    stepLoop.step("run-browser-agent") { steps.runBrowserAgent() }
                    stepLoop.step("complete-scenario-step") { steps.completeScenarioStep() }
                }

                objLoop.step("complete-objective") { steps.completeObjective() }
            }
            .step("stop-browser-session") { steps.stopBrowserSession() }
            .onError("handle-error") { steps.handleScenarioError() }
            .finish("finish-scenario-runner") { steps.finishScenarioRunner() }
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
