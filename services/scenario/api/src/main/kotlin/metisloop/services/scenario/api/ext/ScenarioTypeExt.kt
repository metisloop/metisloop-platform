package metisloop.services.scenario.api.ext

import metisloop.services.scenario.api.ScenarioType

fun ScenarioType.isUnspecified() = this == ScenarioType.SCENARIO_TYPE_UNSPECIFIED

fun ScenarioType.isRegression() = this == ScenarioType.SCENARIO_TYPE_REGRESSION

fun ScenarioType.isExploratory() = this == ScenarioType.SCENARIO_TYPE_EXPLORATORY
