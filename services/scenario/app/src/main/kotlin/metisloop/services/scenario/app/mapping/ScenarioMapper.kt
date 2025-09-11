package metisloop.services.scenario.app.mapping

import java.time.OffsetDateTime
import metisloop.services.scenario.api.Scenario
import metisloop.services.scenario.api.ScenarioRunEventKt.StepExecutedKt.assets
import metisloop.services.scenario.api.ScenarioRunEventKt.objectiveCompleted
import metisloop.services.scenario.api.ScenarioRunEventKt.objectiveStarted
import metisloop.services.scenario.api.ScenarioRunEventKt.scenarioRunCompleted
import metisloop.services.scenario.api.ScenarioRunEventKt.scenarioRunStarted
import metisloop.services.scenario.api.ScenarioRunEventKt.stepExecuted
import metisloop.services.scenario.api.ScenarioRunEventKt.stepGenerated
import metisloop.services.scenario.api.ScenarioType
import metisloop.services.scenario.api.scenario
import metisloop.services.scenario.api.scenarioRunEvent
import metisloop.services.scenario.db.enums.ScenarioType as DbScenarioType
import metisloop.services.scenario.db.tables.records.ObjectivesRecord
import metisloop.services.scenario.db.tables.records.ScenarioRunsRecord
import metisloop.services.scenario.db.tables.records.ScenariosRecord
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent

object ScenarioMapper {

    fun toProtoScenario(record: ScenariosRecord, objectives: List<ObjectivesRecord>) = scenario {
        this.id = record.scenarioId ?: ""
        this.name = record.name ?: ""
        this.description = record.description ?: ""
        this.personaId = record.personaId ?: ""
        this.scenarioType = mapScenarioType(record.scenarioType)
        this.initialUrl = record.initialUrl ?: ""
        record.createdAt?.let { timestamp -> this.createdAt = timestamp.asProtoTimestamp() }
        record.updatedAt?.let { timestamp -> this.updatedAt = timestamp.asProtoTimestamp() }

        // Add objectives
        objectives.forEach { objective ->
            this.objectives.add(
                Scenario.Objective.newBuilder()
                    .setId(objective.objectiveId ?: "")
                    .setGoal(objective.goal ?: "")
                    .apply { objective.expectation?.let { setExpectation(it) } }
                    .build()
            )
        }
    }

    private fun mapScenarioType(scenarioType: DbScenarioType?): ScenarioType {
        return when (scenarioType) {
            DbScenarioType.exploratory -> ScenarioType.SCENARIO_TYPE_EXPLORATORY
            DbScenarioType.regression -> ScenarioType.SCENARIO_TYPE_REGRESSION
            null -> ScenarioType.SCENARIO_TYPE_UNSPECIFIED
        }
    }

    fun fromProtoScenarioType(scenarioType: ScenarioType): DbScenarioType {
        return when (scenarioType) {
            ScenarioType.SCENARIO_TYPE_EXPLORATORY -> DbScenarioType.exploratory
            ScenarioType.SCENARIO_TYPE_REGRESSION -> DbScenarioType.regression
            else -> throw IllegalArgumentException("SCENARIO_TYPE_UNSPECIFIED is not allowed")
        }
    }

    fun asScenarioEvent(scenarioRun: ScenarioRunsRecord) = scenarioRunEvent {
        scenarioRunStarted = scenarioRunStarted {
            runId = scenarioRun.scenarioRunId!!
            scenarioId = scenarioRun.scenarioId!!
            startedAt = OffsetDateTime.now().asProtoTimestamp()
            initialUrl = "TODO"
        }
    }

    fun asScenarioEvent(event: ScenarioRunnerEvent.ObjectiveStarted) = scenarioRunEvent {
        objectiveStarted = objectiveStarted {
            objectiveId = event.objectiveId
            goal = event.objectiveDescription
            assertion = "BLAH"
            startedAt = OffsetDateTime.now().asProtoTimestamp()
        }
    }

    fun asScenarioEvent(event: ScenarioRunnerEvent.ObjectiveCompleted) = scenarioRunEvent {
        objectiveCompleted = objectiveCompleted {
            objectiveId = event.objectiveId
            successful = true
            completedAt = OffsetDateTime.now().asProtoTimestamp()
        }
    }

    fun asScenarioEvent(event: ScenarioRunnerEvent.StepPrepared) = scenarioRunEvent {
        stepGenerated = stepGenerated {
            objectiveId = event.objectiveId
            stepNumber = 123
            description = event.generatedStep.name
            generatedAt = OffsetDateTime.now().asProtoTimestamp()
        }
    }

    fun asScenarioEvent(event: ScenarioRunnerEvent.StepCompleted) = scenarioRunEvent {
        stepExecuted = stepExecuted {
            objectiveId = event.objectiveId
            stepNumber = 123
            description = event.stepName
            successful = event.passed
            executedAt = OffsetDateTime.now().asProtoTimestamp()
            assets = assets {
                recordingUrl = "TODO"
                screenshotUrl.add("TODO")
                htmlSnapshotUrl = "TODO"
            }
        }
    }

    fun asScenarioEvent(
        scenarioRun: ScenarioRunsRecord,
        event: ScenarioRunnerEvent.ScenarioCompleted,
    ) = scenarioRunEvent {
        scenarioRunCompleted = scenarioRunCompleted {
            runId = scenarioRun.scenarioRunId!!
            successful = true
            completedAt = OffsetDateTime.now().asProtoTimestamp()
        }
    }

    fun asScenarioEvent(scenarioRun: ScenarioRunsRecord, event: ScenarioRunnerEvent.ScenarioError) =
        scenarioRunEvent {
            scenarioRunCompleted = scenarioRunCompleted {
                runId = scenarioRun.scenarioRunId!!
                successful = false
                errorMessage = event.errorMessage
                completedAt = OffsetDateTime.now().asProtoTimestamp()
            }
        }
}
