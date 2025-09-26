package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.Attribute
import metisloop.services.persona.api.PreviewPersonaRequest
import metisloop.services.persona.api.attribute
import metisloop.services.persona.api.previewPersonaResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PreviewPersona : BaseVerticle() {

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.PREVIEW_PERSONA_ADDRESS)
    }

    @MessageHandler
    suspend fun onPreviewPersonaRequest(message: Message<PreviewPersonaRequest>) {
        val request = message.body()
        logInfo("Received request to preview persona: $request")

        message.reply(
            previewPersonaResponse {
                this.status = successStatus()
                this.attributes.addAll(generateHardcodedAttributes())
            }
        )
    }

    private fun generateHardcodedAttributes(): List<Attribute> =
        listOf(
            attribute {
                this.attribute = "detail_oriented"
                this.weight = 85
            },
            attribute {
                this.attribute = "tech_savvy"
                this.weight = 75
            },
            attribute {
                this.attribute = "curious"
                this.weight = 90
            },
            attribute {
                this.attribute = "patient"
                this.weight = 70
            },
            attribute {
                this.attribute = "analytical"
                this.weight = 80
            },
        )
}
