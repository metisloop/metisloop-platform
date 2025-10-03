package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.persona.GenerateSummaryRequest
import metisloop.gateways.metis.api.persona.generateSummaryResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.persona.api.generateSummaryRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GenerateSummaryGateway(context: MetisContext) : BaseVerticle() {

    private val personaClient = context.personaServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.PersonaAddress.GENERATE_SUMMARY_ADDRESS)
    }

    @MessageHandler
    suspend fun onGenerateSummaryRequest(message: Message<GenerateSummaryRequest>) {
        val request = message.body()
        logInfo("Received request to generate summary for persona: $request")
        val serviceRequest = generateSummaryRequest {
            this.name = request.name
            this.description = request.description
            this.weights.addAll(request.weightsList.map { asServicePersonaWeight(it) })
            this.attributes.addAll(request.attributesList.map { asServiceAttribute(it) })
        }

        val response = personaClient.generateSummary(message.headers(), serviceRequest)
        message.reply(
            generateSummaryResponse {
                this.status = response.status
                if (response.hasSummary()) {
                    this.summary = response.summary
                }
            }
        )
    }
}
