package metisloop.services.model.app.api.tools

import metisloop.services.model.app.api.ParameterSchema
import metisloop.services.model.app.api.Tool
import metisloop.services.model.app.api.ToolCall
import metisloop.services.model.app.api.tool

/**
 * Built-in weather tool that simulates weather data lookup. This serves as an example tool and can
 * be replaced with real weather API integration.
 */
class WeatherTool : ToolProvider {

    override fun tool(): Tool = tool {
        this.name = "get_weather"
        this.description = "Get the current weather for a location"
        this.parameterSchemas.put(
            "location",
            ParameterSchema.newBuilder()
                .setType("string")
                .setDescription("The location to get weather for (e.g., 'San Francisco', 'London')")
                .build(),
        )
        this.parameterSchemas.put(
            "unit",
            ParameterSchema.newBuilder()
                .setType("string")
                .setDescription(
                    "Temperature unit: 'fahrenheit' or 'celsius' (default: 'fahrenheit')"
                )
                .build(),
        )
    }

    override suspend fun execute(toolCall: ToolCall): String {
        val location =
            toolCall.argumentsMap["location"]
                ?: throw IllegalArgumentException("Missing required parameter: location")
        val unit = toolCall.argumentsMap["unit"] ?: "fahrenheit"

        return simulateWeatherLookup(location, unit)
    }

    /** Simulate weather lookup - replace with real API integration */
    private fun simulateWeatherLookup(location: String, unit: String): String {
        val baseData =
            when (location.lowercase()) {
                "san francisco" -> WeatherData(72, "sunny", 65)
                "london" -> WeatherData(58, "cloudy", 80)
                "new york" -> WeatherData(65, "partly cloudy", 70)
                "tokyo" -> WeatherData(75, "clear", 55)
                "paris" -> WeatherData(62, "overcast", 75)
                else -> WeatherData(70, "unknown", 50)
            }

        // Convert temperature if needed
        val temperature =
            if (unit.lowercase() == "celsius") {
                ((baseData.temperature - 32) * 5 / 9).toInt()
            } else {
                baseData.temperature
            }

        val unitSymbol = if (unit.lowercase() == "celsius") "°C" else "°F"

        return """
        {
            "location": "$location",
            "temperature": $temperature,
            "unit": "$unitSymbol",
            "condition": "${baseData.condition}",
            "humidity": ${baseData.humidity},
            "timestamp": "${System.currentTimeMillis()}",
            "source": "builtin_weather_tool"
        }
        """
            .trimIndent()
    }

    private data class WeatherData(
        val temperature: Int, // Fahrenheit
        val condition: String,
        val humidity: Int,
    )
}
