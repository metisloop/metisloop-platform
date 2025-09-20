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
            .start("start-scenario-runner") { commands.startScenarioRunner() }
            .step("start-browser-agent") { commands.startBrowserAgent() }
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
            .step("stop-browser-agent") { commands.stopBrowserAgent() }
            .onError("handle-error") { commands.handleScenarioError() }
            .finish("finish-scenario-runner") { commands.finishScenarioRunner() }
            .build()
}
