package metisloop.workflow.flows.prompt

import metisloop.services.model.app.api.client.ModelChatService
import metisloop.services.model.app.api.client.ModelServiceClient
import metisloop.services.model.app.api.client.singleTextMessage

/**
 * PromptRunner provides a unified interface for executing prompt templates with model services. It
 * combines template rendering and model execution in a single operation.
 */
object PromptRunner {

    /**
     * Executes a prompt template with the given context and returns the model response.
     *
     * @param T The context type for the prompt template
     * @param R The response type expected from the model
     * @param template The prompt template to render and execute
     * @param context The context data to render the template with
     * @param modelServiceClient The model service client to use for execution
     * @param options Optional chat options for model configuration
     * @return The parsed response from the model
     */
    inline fun <T, reified R : Any> run(
        template: PromptTemplate<T>,
        context: T,
        modelServiceClient: ModelServiceClient,
        options: ModelChatService.ChatOptions = ModelChatService.ChatOptions(),
    ): R {
        val chatService = modelServiceClient.chatService()
        val renderedPrompt = template.render(context)
        return chatService.runChatRequest<R>(singleTextMessage(renderedPrompt), options)
    }

    /**
     * Executes a prompt template with the given context using a custom chat service. This allows
     * for more control over model configuration and tool usage.
     *
     * @param T The context type for the prompt template
     * @param R The response type expected from the model
     * @param template The prompt template to render and execute
     * @param context The context data to render the template with
     * @param chatService The configured chat service to use
     * @return The parsed response from the model
     */
    inline fun <T, reified R : Any> run(
        template: PromptTemplate<T>,
        context: T,
        chatService: ModelChatService,
    ): R {
        val renderedPrompt = template.render(context)
        return chatService.runChatRequest<R>(singleTextMessage(renderedPrompt))
    }
}
