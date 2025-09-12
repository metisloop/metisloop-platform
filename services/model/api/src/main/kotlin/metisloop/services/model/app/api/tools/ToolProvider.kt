package metisloop.services.model.app.api.tools

import metisloop.services.model.app.api.Tool

interface ToolProvider : ToolExecutor {

    fun tool(): Tool
}
