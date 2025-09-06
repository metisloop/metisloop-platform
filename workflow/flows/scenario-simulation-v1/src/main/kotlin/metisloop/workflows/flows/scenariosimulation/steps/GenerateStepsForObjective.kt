package metisloop.workflows.flows.scenariosimulation.steps

import kotlin.random.Random
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariosimulation.domain.*
import metisloop.workflows.flows.scenariosimulation.domain.ScenarioSimulationEventKt.stepGenerated
import metisloop.workflows.flows.scenariosimulation.getCurrentObjective

class GenerateStepsForObjective :
    StepNodeVerticle<ScenarioSimulationAggregate, ScenarioSimulationEvent>() {

    override fun onStep(aggregate: ScenarioSimulationAggregate): List<ScenarioSimulationEvent> =
        buildList {
            val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
            val objectiveIndex = aggregate.currentObjectiveIndex

            // Generate random number of steps (1-5) for this objective
            val numberOfSteps = Random.nextInt(1, 6)

            repeat(numberOfSteps) { stepIndex ->
                val stepName = "Objective ${objectiveIndex + 1}, Step ${stepIndex + 1}"
                val stepDescription =
                    generateStepDescription(currentObjective, stepIndex + 1, numberOfSteps)

                add(
                    scenarioSimulationEvent {
                        this.stepGenerated = stepGenerated {
                            this.objectiveIndex = objectiveIndex
                            this.stepIndex = stepIndex
                            this.stepName = stepName
                            this.stepDescription = stepDescription
                        }
                    }
                )
            }
        }

    private fun generateStepDescription(
        objective: ScenarioSimulationAggregate.ScenarioObjective,
        stepNumber: Int,
        totalSteps: Int,
    ): String {
        val actionVerbs =
            listOf(
                "Verify",
                "Navigate",
                "Click",
                "Enter",
                "Validate",
                "Check",
                "Confirm",
                "Test",
                "Ensure",
            )
        val actionTargets =
            listOf(
                "element",
                "page",
                "form",
                "button",
                "link",
                "field",
                "content",
                "data",
                "functionality",
            )

        val verb = actionVerbs.random()
        val target = actionTargets.random()

        return "$verb $target for objective: '${objective.description}' (Step $stepNumber of $totalSteps)"
    }
}
