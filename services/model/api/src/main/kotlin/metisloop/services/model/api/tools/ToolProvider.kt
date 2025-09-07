package metisloop.services.model.api.tools

import metisloop.services.model.api.Tool

interface ToolProvider : ToolExecutor {

    fun tool(): Tool
}
