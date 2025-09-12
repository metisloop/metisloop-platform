package metisloop.services.model.app.api.tools

import metisloop.services.model.app.api.Tool

interface McpToolProvider : ToolExecutor {

    suspend fun connect()

    suspend fun disconnect()

    suspend fun retrieveTools(): List<Tool>
}
