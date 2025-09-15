package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjectiveStatus
import metisloop.workflows.flows.scenariorunner.v1.*

class RunBrowserAgent(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val browserService = nodeContext.browserUseServiceClient.service()
        val sessionId = aggregate.browserSessionId

        val currentObjectiveStatus = aggregate.getCurrentObjectiveStatus() ?: return emptyList()

        // Find the next unexecuted step
        val currentStep =
            currentObjectiveStatus.stepsList.firstOrNull { !it.executed } ?: return emptyList()

        val prompt =
            """
            ONLY execute this step, do not execute any additional steps: ${currentStep.stepDescription}
        """
                .trimIndent()

        logInfo("Executing browser step: ${currentStep.stepDescription}")

        // Execute the current step
        val runResult = browserService.runAgent<String>(sessionId, prompt)

        logInfo("Browser step completed - Task completed: ${runResult.taskCompleted}")
        logInfo("Run ID: ${runResult.runId}")

        // Return empty list as step completion will be handled by CompleteScenarioStep
        return emptyList()
    }
}
