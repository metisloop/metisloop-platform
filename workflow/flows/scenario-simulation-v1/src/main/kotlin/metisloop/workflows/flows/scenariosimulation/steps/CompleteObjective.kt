package metisloop.workflows.flows.scenariosimulation.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariosimulation.domain.*
import metisloop.workflows.flows.scenariosimulation.domain.ScenarioSimulationEventKt.objectiveCompleted
import metisloop.workflows.flows.scenariosimulation.getCurrentObjectiveStatus

class CompleteObjective : StepNodeVerticle<ScenarioSimulationAggregate, ScenarioSimulationEvent>() {

    override fun onStep(aggregate: ScenarioSimulationAggregate): List<ScenarioSimulationEvent> =
        buildList {
            val currentObjectiveStatus = aggregate.getCurrentObjectiveStatus() ?: return emptyList()
            val objectiveIndex = aggregate.currentObjectiveIndex

            // Calculate overall pass/fail for this objective
            val passedSteps = currentObjectiveStatus.stepsList.count { it.passed }
            val totalSteps = currentObjectiveStatus.stepsCount

            // Objective passes if more than 50% of steps passed
            val overallPassed = passedSteps > (totalSteps / 2)

            add(
                scenarioSimulationEvent {
                    this.objectiveCompleted = objectiveCompleted {
                        this.objectiveIndex = objectiveIndex
                        this.objectiveDescription = currentObjectiveStatus.objectiveDescription
                        this.overallPassed = overallPassed
                        this.totalSteps = totalSteps
                        this.passedSteps = passedSteps
                    }
                }
            )
        }
}
