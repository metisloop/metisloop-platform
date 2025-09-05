rootProject.name = "metisloop-platform"

include("shared:api")
include("shared:tools")
include("shared:lib")
include("shared:test")

include("tests:sandbox")
include("tests:shared")

include("gateways:metis:api")

include("services:persona:api")
include("services:persona:app")
include("services:persona:db")

