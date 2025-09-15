rootProject.name = "metisloop-platform"

include("shared:proto")
include("shared:tools")
include("shared:lib")
include("shared:test")

include("tests:sandbox")
include("tests:shared")
include("tests:integration")

include("gateways:metis:api")
include("gateways:metis:app")

include("services:browser-use:api")
include("services:browser-use:app")

include("services:persona:api")
include("services:persona:app")
include("services:persona:db")

include("services:flow:api")
include("services:flow:app")
include("services:flow:db")

include("services:model:api")
include("services:model:app")

include("services:scenario:api")
include("services:scenario:app")
include("services:scenario:db")

include("workflow:domain")
include("workflow:graph")
include("workflow:controller")

include("workflow:flows:shared")
include("workflow:flows:prompts")

include("workflow:flows:scenario-runner-v1")
include("workflow:flows:scenario-steps-v1")

include("orchestrator")



