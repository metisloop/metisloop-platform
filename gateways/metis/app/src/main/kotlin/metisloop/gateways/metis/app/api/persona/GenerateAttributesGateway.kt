package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.persona.GenerateAttributesRequest
import metisloop.gateways.metis.api.persona.generateAttributesResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.persona.api.generateAttributesRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GenerateAttributesGateway(context: MetisContext) : BaseVerticle() {

    private val personaClient = context.personaServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.PersonaAddress.GENERATE_ATTRIBUTES_ADDRESS)
    }

    @MessageHandler
    suspend fun onGenerateAttributesRequest(message: Message<GenerateAttributesRequest>) {
        val request = message.body()
        logInfo("Received request to generate attributes for persona: $request")
        val serviceRequest = generateAttributesRequest {
            this.name = request.name
            this.description = request.description
            this.weights.addAll(request.weightsList.map { asServicePersonaWeight(it) })
        }

        val response = personaClient.generateAttributes(message.headers(), serviceRequest)
        message.reply(
            generateAttributesResponse {
                this.status = response.status
                this.attributes.addAll(response.attributesList.map { asGatewayAttribute(it) })
            }
        )
    }
}
