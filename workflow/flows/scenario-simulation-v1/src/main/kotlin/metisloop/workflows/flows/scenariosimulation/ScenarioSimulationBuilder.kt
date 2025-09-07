package metisloop.workflows.flows.scenariosimulation

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.FlowServices
import metisloop.workflow.graph.builder.WorkflowBuilderStart
import metisloop.workflows.flows.scenariosimulation.domain.*
import metisloop.workflows.flows.scenariosimulation.steps.ScenarioSimulationSteps

class ScenarioSimulationBuilder(flowServices: FlowServices) :
    FlowBuilder<ScenarioSimulationInput, ScenarioSimulationAggregate, ScenarioSimulationEvent> {

    override fun name() = FlowName.SCENARIO_SIMULATION_V1

    override fun build() =
        buildWorkflow()
            .start("initialize") { steps.initialize }
            .loop({ !it.hasMoreObjectivesToProcess() }) { objLoop ->
                objLoop.step("generate-steps-for-objective") { steps.generateStepsForObjective }
                objLoop.loop({ !it.hasMoreStepsInCurrentObjective() }) { stepLoop ->
                    stepLoop.step("execute-step") { steps.executeStep }
                }
                objLoop.step("complete-objective") { steps.completeObjective }
            }
            .finish("complete-simulation") { steps.completeSimulation }
            .build()

    private val steps = ScenarioSimulationSteps()
}

// Extension function to avoid verbose type parameters when the types are already known from
// FlowBuilder context
private fun <
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> FlowBuilder<INPUT, AGGREGATE, EVENT>.buildWorkflow():
    WorkflowBuilderStart<INPUT, AGGREGATE, EVENT> {
    return metisloop.workflow.graph.buildWorkflow()
}

internal fun ScenarioSimulationAggregate.hasMoreObjectivesToProcess(): Boolean =
    currentObjectiveIndex < totalObjectives

internal fun ScenarioSimulationAggregate.hasMoreStepsInCurrentObjective(): Boolean =
    if (currentObjectiveIndex < objectiveStatusesCount) {
        val currentObjectiveStatus = objectiveStatusesList[currentObjectiveIndex]
        currentStepIndex < currentObjectiveStatus.totalStepsForObjective
    } else {
        false
    }

internal fun ScenarioSimulationAggregate.getCurrentObjective():
    ScenarioSimulationAggregate.ScenarioObjective? =
    if (currentObjectiveIndex < objectivesCount) objectivesList[currentObjectiveIndex] else null

internal fun ScenarioSimulationAggregate.getCurrentObjectiveStatus():
    ScenarioSimulationAggregate.ObjectiveStatus? =
    if (currentObjectiveIndex < objectiveStatusesCount) objectiveStatusesList[currentObjectiveIndex]
    else null
