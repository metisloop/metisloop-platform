package metisloop.workflows.flows.scenariorunner.domain

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflows.flows.scenariorunner.commands.ScenarioRunnerCommands
import metisloop.workflows.flows.scenariorunner.model.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput

class ScenarioRunnerFlowBuilder(nodeContext: NodeContext) :
    FlowBuilder<ScenarioRunnerInput, ScenarioRunnerAggregate, ScenarioRunnerEvent> {

    private val commands = ScenarioRunnerCommands(nodeContext)

    override fun name() = FlowName.SCENARIO_RUNNER_V1

    override fun build() =
        buildFlow()
            .start(nodeId = "start-scenario-runner") { commands.startScenarioRunner() }
            .step(nodeId = "start-browser-agent", retries = 3) { commands.startBrowserAgent() }
            .whileTrue({ it.hasMoreObjectivesToProcess() }) { objLoop ->
                objLoop.step(nodeId = "start-objective") { commands.startObjective() }
                objLoop.route({ it.isExploratory() }) { route ->
                    route.step(nodeId = "generate-exploratory-steps", retries = 3) {
                        commands.generateExploratorySteps()
                    }
                }
                objLoop.route({ it.isRegression() }) { route ->
                    route.step(nodeId = "publish-regression-steps") {
                        commands.publishRegressionSteps()
                    }
                }

                objLoop.whileTrue({ it.hasMoreStepsInCurrentObjective() }) { stepLoop ->
                    stepLoop.step(nodeId = "start-step") { commands.startStep() }
                    stepLoop.step(nodeId = "run-browser-agent") { commands.runBrowserAgent() }
                    stepLoop.step(nodeId = "complete-step") { commands.completeStep() }
                }

                objLoop.step(nodeId = "complete-objective") { commands.completeObjective() }
            }
            .step(nodeId = "stop-browser-agent") { commands.stopBrowserAgent() }
            .onError(nodeId = "handle-error") { commands.handleScenarioError() }
            .finish(nodeId = "finish-scenario-runner") { commands.finishScenarioRunner() }
            .build()
}
