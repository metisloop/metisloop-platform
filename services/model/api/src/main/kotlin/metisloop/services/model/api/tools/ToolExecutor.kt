package metisloop.services.model.api.tools

import metisloop.services.model.api.ToolCall

interface ToolExecutor {

    suspend fun execute(toolCall: ToolCall): String
}
