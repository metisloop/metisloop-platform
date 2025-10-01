package metisloop.workflows.flows.interviewsession.commands

import metisloop.workflow.flows.shared.NodeContext

class InterviewSessionCommands(private val nodeContext: NodeContext) {

    fun startInterviewSession() = StartInterviewSession(nodeContext)

    fun handleSessionInput() = HandleSessionInput(nodeContext)

    fun shufflePersonaResponses() = ShufflePersonaResponses(nodeContext)

    fun generateNextPersonaResponse() = GenerateNextPersonaResponse(nodeContext)

    fun finishInterviewSession() = FinishInterviewSession(nodeContext)
}
