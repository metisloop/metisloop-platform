rootProject.name = "metisloop-platform"

include("shared:tools")
include("shared:lib")
include("shared:test")

include("tests:sandbox")
include("tests:shared")
include("tests:integration")

include("gateways:metis:api")
include("gateways:metis:app")

include("services:browseragent:api")
include("services:browseragent:app")
include("services:browseragent:db")

include("services:persona:api")
include("services:persona:app")
include("services:persona:db")

include("services:account:api")
include("services:account:app")
include("services:account:db")

include("services:flow:api")
include("services:flow:app")
include("services:flow:db")

include("services:model:api")
include("services:model:app")
include("services:model:db")

include("services:scenario:api")
include("services:scenario:app")
include("services:scenario:db")

include("services:interview:api")
include("services:interview:app")
include("services:interview:db")

include("workflow:domain")
include("workflow:graph")
include("workflow:controller")
include("workflow:flows:shared")
include("workflow:flows:scenario-runner-v1")
include("workflow:flows:interview-session-v1")

include("orchestrator")



