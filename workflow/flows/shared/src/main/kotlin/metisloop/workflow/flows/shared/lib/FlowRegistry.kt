package metisloop.workflow.flows.shared.lib

class FlowRegistry {

    private val definitions = mutableMapOf<String, FlowBuilder<*, *, *>>()
    private val domains = mutableMapOf<String, FlowDomain<*, *, *>>()

    fun register(definition: FlowBuilder<*, *, *>, domain: FlowDomain<*, *, *>) {
        definitions[definition.name()] = definition
        domains[domain.workflowName()] = domain
    }

    fun resolve(name: String): Pair<FlowBuilder<*, *, *>, FlowDomain<*, *, *>>? {
        val definition = definitions[name]
        val domain = domains[name]
        return if (definition != null && domain != null) {
            definition to domain
        } else {
            null
        }
    }
}
