package metisloop.services.model.app.api.tools

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import metisloop.services.model.app.api.ParameterSchema
import metisloop.services.model.app.api.Tool
import metisloop.services.model.app.api.ToolCall
import metisloop.services.model.app.api.tool

/**
 * Built-in time tool that provides current time information for different timezones. This serves as
 * an example tool and provides real timezone functionality.
 */
class TimeTool : ToolProvider {

    override fun tool(): Tool = tool {
        this.name = "get_time"
        this.description = "Get the current time for a timezone"
        this.parameterSchemas.put(
            "timezone",
            ParameterSchema.newBuilder()
                .setType("string")
                .setDescription(
                    "The timezone to get time for (e.g., 'America/New_York', 'EST', 'UTC')"
                )
                .build(),
        )
        this.parameterSchemas.put(
            "format",
            ParameterSchema.newBuilder()
                .setType("string")
                .setDescription("Time format: '12hour' or '24hour' (default: '12hour')")
                .build(),
        )
    }

    override suspend fun execute(toolCall: ToolCall): String {
        val timezone =
            toolCall.argumentsMap["timezone"]
                ?: throw IllegalArgumentException("Missing required parameter: timezone")
        val format = toolCall.argumentsMap["format"] ?: "12hour"

        return getCurrentTime(timezone, format)
    }

    /** Get current time for the specified timezone */
    private fun getCurrentTime(timezone: String, format: String): String {
        try {
            val zoneId = parseTimezone(timezone)
            val now = Instant.now()
            val zonedDateTime = now.atZone(zoneId)

            val timeFormatter =
                if (format == "24hour") {
                    DateTimeFormatter.ofPattern("HH:mm:ss")
                } else {
                    DateTimeFormatter.ofPattern("h:mm:ss a")
                }

            val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

            return """
            {
                "timezone": "$timezone",
                "zone_id": "${zoneId.id}",
                "time": "${zonedDateTime.format(timeFormatter)}",
                "date": "${zonedDateTime.format(dateFormatter)}",
                "format": "$format",
                "day_of_week": "${zonedDateTime.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}",
                "utc_offset": "${zonedDateTime.offset}",
                "timestamp": ${now.epochSecond},
                "source": "builtin_time_tool"
            }
            """
                .trimIndent()
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid timezone: $timezone. Error: ${e.message}")
        }
    }

    /** Parse timezone string to ZoneId, handling common timezone abbreviations */
    private fun parseTimezone(timezone: String): ZoneId {
        return when (timezone.lowercase()) {
            "est",
            "eastern" -> ZoneId.of("America/New_York")
            "pst",
            "pacific" -> ZoneId.of("America/Los_Angeles")
            "mst",
            "mountain" -> ZoneId.of("America/Denver")
            "cst",
            "central" -> ZoneId.of("America/Chicago")
            "gmt",
            "utc" -> ZoneId.of("UTC")
            "bst" -> ZoneId.of("Europe/London")
            "cet" -> ZoneId.of("Europe/Paris")
            "jst" -> ZoneId.of("Asia/Tokyo")
            "ist" -> ZoneId.of("Asia/Kolkata")
            "aest" -> ZoneId.of("Australia/Sydney")
            else -> {
                // Try to parse as standard timezone ID
                try {
                    ZoneId.of(timezone)
                } catch (e: Exception) {
                    // Fallback to common city-based guessing
                    when {
                        timezone.lowercase().contains("new york") -> ZoneId.of("America/New_York")
                        timezone.lowercase().contains("london") -> ZoneId.of("Europe/London")
                        timezone.lowercase().contains("tokyo") -> ZoneId.of("Asia/Tokyo")
                        timezone.lowercase().contains("paris") -> ZoneId.of("Europe/Paris")
                        timezone.lowercase().contains("sydney") -> ZoneId.of("Australia/Sydney")
                        timezone.lowercase().contains("los angeles") ->
                            ZoneId.of("America/Los_Angeles")
                        else -> throw IllegalArgumentException("Unknown timezone: $timezone")
                    }
                }
            }
        }
    }
}
