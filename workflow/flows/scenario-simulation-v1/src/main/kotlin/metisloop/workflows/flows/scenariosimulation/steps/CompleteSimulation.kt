package metisloop.workflows.flows.scenariosimulation.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariosimulation.domain.*
import metisloop.workflows.flows.scenariosimulation.domain.ScenarioSimulationEventKt.flowCompleted

class CompleteSimulation :
    StepNodeVerticle<ScenarioSimulationAggregate, ScenarioSimulationEvent>() {

    override fun onStep(aggregate: ScenarioSimulationAggregate): List<ScenarioSimulationEvent> =
        buildList {
            // Calculate final statistics
            val totalObjectives = aggregate.totalObjectives
            val passedObjectives = aggregate.passedObjectives
            val totalSteps = aggregate.totalSteps
            val passedSteps = aggregate.passedSteps

            // Simulation is successful if more than 50% of objectives passed
            val simulationSuccessful = passedObjectives > (totalObjectives / 2)

            add(
                scenarioSimulationEvent {
                    this.flowCompleted = flowCompleted {
                        this.totalObjectives = totalObjectives
                        this.passedObjectives = passedObjectives
                        this.totalSteps = totalSteps
                        this.passedSteps = passedSteps
                        this.simulationSuccessful = simulationSuccessful
                    }
                }
            )
        }
}
