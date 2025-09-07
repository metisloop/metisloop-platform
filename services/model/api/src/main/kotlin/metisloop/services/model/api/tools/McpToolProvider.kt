package metisloop.services.model.api.tools

import metisloop.services.model.api.Tool

interface McpToolProvider : ToolExecutor {

    suspend fun connect()

    suspend fun disconnect()

    suspend fun retrieveTools(): List<Tool>
}
