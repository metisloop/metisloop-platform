package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.persona.GenerateWeightsRequest
import metisloop.gateways.metis.api.persona.generateWeightsResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.persona.api.generateWeightsRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GenerateWeightsGateway(context: MetisContext) : BaseVerticle() {

    private val personaClient = context.personaServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.PersonaAddress.GENERATE_WEIGHTS_ADDRESS)
    }

    @MessageHandler
    suspend fun onGenerateWeightsRequest(message: Message<GenerateWeightsRequest>) {
        val request = message.body()
        logInfo("Received request to generate weights for persona: $request")
        val serviceRequest = generateWeightsRequest {
            this.name = request.name
            this.description = request.description
            this.weightDetails.addAll(
                request.weightDetailsList.map { detail ->
                    metisloop.services.persona.api.GenerateWeightsRequest.WeightDetail.newBuilder()
                        .setName(detail.name)
                        .setDescription(detail.description)
                        .build()
                }
            )
        }

        val response = personaClient.generateWeights(message.headers(), serviceRequest)
        message.reply(
            generateWeightsResponse {
                this.status = response.status
                this.weights.addAll(response.weightsList.map { asGatewayPersonaWeight(it) })
            }
        )
    }
}
