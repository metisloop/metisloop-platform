package metisloop.services.model.api.tools

import kotlinx.coroutines.runBlocking
import metisloop.services.model.api.Tool
import metisloop.services.model.api.ToolCall
import metisloop.services.model.api.tool

class ToolRegistry {

    private val toolExecutors = mutableMapOf<String, ToolExecutor>()
    private val tools = mutableListOf<Tool>()

    fun register(toolProvider: ToolProvider) {
        toolExecutors[toolProvider.tool().name] = toolProvider
        tools.add(toolProvider.tool())
    }

    fun register(toolDefinition: McpToolProvider) {
        runBlocking {
            toolDefinition.connect()
            toolDefinition.retrieveTools().forEach {
                toolExecutors[it.name] = toolDefinition
                tools.add(it)
            }
        }
    }

    fun tools(): List<Tool> {
        return tools
    }

    suspend fun executeTool(toolCall: ToolCall): String {
        val tool =
            toolExecutors[toolCall.name]
                ?: throw IllegalArgumentException("Tool not found: ${toolCall.name}")

        return tool.execute(toolCall)
    }
}
