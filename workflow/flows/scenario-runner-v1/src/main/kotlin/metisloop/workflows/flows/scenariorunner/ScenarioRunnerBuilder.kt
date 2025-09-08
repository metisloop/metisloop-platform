package metisloop.workflows.flows.scenariorunner

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.FlowServices
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInput
import metisloop.workflows.flows.scenariorunner.steps.ScenarioRunnerSteps

class ScenarioRunnerBuilder(flowServices: FlowServices) :
    FlowBuilder<ScenarioRunnerInput, ScenarioRunnerAggregate, ScenarioRunnerEvent> {

    override fun name() = FlowName.SCENARIO_RUNNER_V1

    override fun build() =
        buildFlow()
            .start("initialize") { steps.initialize }
            .loop({ !it.hasMoreObjectivesToProcess() }) { objLoop ->
                objLoop.step("start-objective") { steps.startObjective }
                objLoop.route({ it.isExploratory() }) {
                    it.step("generate-exploratory-steps") { steps.generateExploratorySteps }
                }
                objLoop.route({ it.isRegression() }) {
                    it.step("publish-regression-steps") { steps.publishRegressionSteps }
                }
                objLoop.loop({ !it.hasMoreStepsInCurrentObjective() }) { stepLoop ->
                    stepLoop.step("start-step") { steps.startStep }
                    // work will be done here
                    stepLoop.step("complete-step") { steps.completeStep }
                }
                objLoop.step("complete-objective") { steps.completeObjective }
            }
            .onError("handle-error") { steps.handleScenarioError }
            .finish("complete-simulation") { steps.completeSimulation }
            .build()

    private val steps = ScenarioRunnerSteps(flowServices)
}

internal fun ScenarioRunnerAggregate.hasMoreObjectivesToProcess(): Boolean =
    currentObjectiveIndex < totalObjectives

internal fun ScenarioRunnerAggregate.hasMoreStepsInCurrentObjective(): Boolean {
    val currentObjective = getCurrentObjective() ?: return false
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
    val currentObjective = getCurrentObjective()
    return currentObjective?.stepsCount == 0
}

internal fun ScenarioRunnerAggregate.isRegression(): Boolean {
    val currentObjective = getCurrentObjective()
    return currentObjective?.stepsCount ?: 0 > 0
}
