package metisloop.services.model.app.api.tools

import metisloop.services.model.app.api.ToolCall

interface ToolExecutor {

    suspend fun execute(toolCall: ToolCall): String
}
