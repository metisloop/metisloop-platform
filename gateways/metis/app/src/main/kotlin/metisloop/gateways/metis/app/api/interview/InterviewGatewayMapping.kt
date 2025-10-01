package metisloop.gateways.metis.app.api.interview

import metisloop.gateways.metis.api.interview.InterviewSessionKt.interviewer
import metisloop.gateways.metis.api.interview.InterviewSessionKt.persona
import metisloop.gateways.metis.api.interview.InterviewerRole as GatewayInterviewerRole
import metisloop.gateways.metis.api.interview.interviewSession
import metisloop.gateways.metis.api.interview.personaContext
import metisloop.services.interview.api.InterviewSession as ServiceInterviewSession
import metisloop.services.interview.api.InterviewerRole as ServiceInterviewerRole

fun asGatewayInterviewSession(session: ServiceInterviewSession) = interviewSession {
    this.id = session.id
    this.orgId = session.orgId
    this.interviewers.addAll(
        session.interviewersList.map { i ->
            interviewer {
                this.userId = i.userId
                this.role = asGatewayInterviewerRole(i.role)
            }
        }
    )
    this.personas.addAll(
        session.personasList.map { p ->
            persona {
                this.personaId = p.personaId
                this.context = personaContext {
                    this.scenarioRunIds.addAll(p.context.scenarioRunIdsList)
                }
            }
        }
    )
    this.createdAt = session.createdAt
    this.updatedAt = session.updatedAt
}

fun asGatewayInterviewerRole(role: ServiceInterviewerRole) =
    when (role) {
        ServiceInterviewerRole.INTERVIEWER_ROLE_UNSPECIFIED ->
            GatewayInterviewerRole.INTERVIEWER_ROLE_UNSPECIFIED
        ServiceInterviewerRole.INTERVIEWER_ROLE_MODERATOR ->
            GatewayInterviewerRole.INTERVIEWER_ROLE_MODERATOR
        ServiceInterviewerRole.UNRECOGNIZED -> GatewayInterviewerRole.UNRECOGNIZED
    }
