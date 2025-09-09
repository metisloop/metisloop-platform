package metisloop.workflow.flows.shared

import com.google.protobuf.GeneratedMessage

class FlowRegistry {

    private val definitions = mutableMapOf<String, FlowBuilder<*, *, *>>()
    private val domains = mutableMapOf<String, FlowDomain<*, *, *>>()

    fun <A : GeneratedMessage, B : GeneratedMessage, C : GeneratedMessage> register(
        definition: FlowBuilder<A, B, C>,
        domain: FlowDomain<A, B, C>,
    ) {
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
