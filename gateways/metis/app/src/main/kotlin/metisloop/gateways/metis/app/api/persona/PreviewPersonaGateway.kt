package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.PreviewPersonaRequest
import metisloop.gateways.metis.api.previewPersonaResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.persona.api.previewPersonaRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PreviewPersonaGateway(context: MetisContext) : BaseVerticle() {

    private val personaClient = context.personaServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.PersonaAddress.PREVIEW_PERSONA_ADDRESS)
    }

    @MessageHandler
    suspend fun onPreviewPersonaRequest(message: Message<PreviewPersonaRequest>) {
        val request = message.body()
        logInfo("Received request to preview persona: $request")
        val serviceRequest = previewPersonaRequest {
            this.name = request.name
            this.description = request.description
            this.weights.addAll(request.weightsList.map { asServicePersonaWeight(it) })
        }

        val response = personaClient.previewPersona(message.headers(), serviceRequest)
        message.reply(
            previewPersonaResponse {
                this.status = response.status
                this.attributes.addAll(response.attributesList.map { asGatewayAttribute(it) })
            }
        )
    }
}
