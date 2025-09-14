package metisloop.services.scenario.app.api

import metisloop.services.flow.api.FlowRun.FlowRunStatus
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.scenario.api.Scenario
import metisloop.services.scenario.api.ScenarioRun
import metisloop.services.scenario.api.ScenarioRunEventKt
import metisloop.services.scenario.api.scenario
import metisloop.services.scenario.api.scenarioRunEvent
import metisloop.services.scenario.db.enums.ScenarioType
import metisloop.services.scenario.db.tables.records.ObjectivesRecord
import metisloop.services.scenario.db.tables.records.ScenarioRunsRecord
import metisloop.services.scenario.db.tables.records.ScenariosRecord
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent

object ScenarioMapper {

    fun asScenarioRunStatus(flowRunStatus: FlowRunStatus): ScenarioRun.RunStatus {
        return when (flowRunStatus) {
            FlowRunStatus.FLOW_RUN_STATUS_UNSPECIFIED ->
                ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
            FlowRunStatus.FLOW_RUN_STATUS_QUEUED -> ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
            FlowRunStatus.FLOW_RUN_STATUS_RUNNING -> ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
            FlowRunStatus.FLOW_RUN_STATUS_COMPLETED -> ScenarioRun.RunStatus.RUN_STATUS_COMPLETED
            FlowRunStatus.FLOW_RUN_STATUS_FAILED -> ScenarioRun.RunStatus.RUN_STATUS_FAILED
            FlowRunStatus.UNRECOGNIZED -> ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
        }
    }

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
                    .setGoal(objective.objectiveGoal ?: "")
                    .apply { objective.objectiveAssertion?.let { setAssertion(it) } }
                    .build()
            )
        }
    }

    private fun mapScenarioType(
        scenarioType: ScenarioType?
    ): metisloop.services.scenario.api.ScenarioType {
        return when (scenarioType) {
            ScenarioType.exploratory ->
                metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_EXPLORATORY
            ScenarioType.regression ->
                metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_REGRESSION
            null -> metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_UNSPECIFIED
        }
    }

    fun fromProtoScenarioType(
        scenarioType: metisloop.services.scenario.api.ScenarioType
    ): ScenarioType {
        return when (scenarioType) {
            metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_EXPLORATORY ->
                ScenarioType.exploratory
            metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_REGRESSION ->
                ScenarioType.regression
            else -> throw IllegalArgumentException("SCENARIO_TYPE_UNSPECIFIED is not allowed")
        }
    }

    fun asScenarioEvent(
        scenarioRun: ScenarioRunsRecord,
        event: ScenarioRunnerEvent.RegressionScenarioStarted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        scenarioRunStarted =
            ScenarioRunEventKt.scenarioRunStarted {
                runId = scenarioRun.scenarioRunId!!
                scenarioId = scenarioRun.scenarioId!!
                startedAt = metadata.createdAt
                initialUrl = event.initialUrl
            }
    }

    fun asScenarioEvent(
        scenarioRun: ScenarioRunsRecord,
        event: ScenarioRunnerEvent.ExploratoryScenarioStarted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        scenarioRunStarted =
            ScenarioRunEventKt.scenarioRunStarted {
                runId = scenarioRun.scenarioRunId!!
                scenarioId = scenarioRun.scenarioId!!
                startedAt = metadata.createdAt
                initialUrl = event.initialUrl
            }
    }

    fun asScenarioEvent(
        event: ScenarioRunnerEvent.ObjectiveStarted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        objectiveStarted =
            ScenarioRunEventKt.objectiveStarted {
                objectiveId = event.objectiveId
                goal = event.objectiveGoal
                assertion = event.objectiveAssertion
                assertion = "BLAH"
                startedAt = metadata.createdAt
            }
    }

    fun asScenarioEvent(
        event: ScenarioRunnerEvent.ObjectiveCompleted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        objectiveCompleted =
            ScenarioRunEventKt.objectiveCompleted {
                objectiveId = event.objectiveId
                successful = true
                completedAt = metadata.createdAt
            }
    }

    fun asScenarioEvent(event: ScenarioRunnerEvent.StepPrepared, metadata: FlowRunEvent.Metadata) =
        scenarioRunEvent {
            stepGenerated =
                ScenarioRunEventKt.stepGenerated {
                    stepId = event.stepId
                    objectiveId = event.objectiveId
                    stepNumber = event.stepNumber
                    description = event.generatedStep.name
                    generatedAt = metadata.createdAt
                }
        }

    fun asScenarioEvent(event: ScenarioRunnerEvent.StepStarted, metadata: FlowRunEvent.Metadata) =
        scenarioRunEvent {
            stepStarted =
                ScenarioRunEventKt.stepStarted {
                    stepId = event.stepId
                    objectiveId = event.objectiveId
                    stepNumber = event.stepNumber
                    startedAt = metadata.createdAt
                }
        }

    fun asScenarioEvent(event: ScenarioRunnerEvent.StepCompleted, metadata: FlowRunEvent.Metadata) =
        scenarioRunEvent {
            stepExecuted =
                ScenarioRunEventKt.stepExecuted {
                    stepId = event.stepId
                    objectiveId = event.objectiveId
                    stepNumber = event.stepNumber
                    description = event.stepName
                    successful = event.passed
                    executedAt = metadata.createdAt
                    assets =
                        ScenarioRunEventKt.StepExecutedKt.assets {
                            recordingUrl = "TODO"
                            screenshotUrls.add("TODO")
                            htmlSnapshotUrl = "TODO"
                        }
                }
        }

    fun asScenarioEvent(
        scenarioRun: ScenarioRunsRecord,
        event: ScenarioRunnerEvent.ScenarioCompleted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        scenarioRunCompleted =
            ScenarioRunEventKt.scenarioRunCompleted {
                runId = scenarioRun.scenarioRunId!!
                successful = true
                completedAt = metadata.createdAt
            }
    }

    fun asScenarioEvent(
        scenarioRun: ScenarioRunsRecord,
        event: ScenarioRunnerEvent.ScenarioError,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        scenarioRunCompleted =
            ScenarioRunEventKt.scenarioRunCompleted {
                runId = scenarioRun.scenarioRunId!!
                successful = false
                errorMessage = event.errorMessage
                completedAt = metadata.createdAt
            }
    }
}
