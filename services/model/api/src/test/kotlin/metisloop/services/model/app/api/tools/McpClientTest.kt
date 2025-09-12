package metisloop.services.model.app.api.tools

import io.mockk.mockk
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import metisloop.services.model.api.ToolCall
import metisloop.services.model.api.toolCall
import metisloop.services.model.api.tools.McpToolClient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test

/**
 * Test class for McpClient focusing on array conversion functionality.
 *
 * This test creates a test-friendly subclass to expose internal conversion methods.
 */
class McpClientTest {

    /** Test-friendly subclass that exposes internal methods for testing */
    class TestableByteToolClient : McpToolClient(mockk(), mockk()) {
        fun testConvertToJsonElement(value: String): JsonElement = convertToJsonElement(value)

        fun testConvertToJsonElements(arguments: Map<String, String>): Map<String, Any?> =
            convertToJsonElements(arguments)
    }

    private val testClient = TestableByteToolClient()

    @Test
    fun `convertToJsonElement should handle string values correctly`() {
        val result = testClient.testConvertToJsonElement("hello world")

        assertInstanceOf(JsonPrimitive::class.java, result)
        assertEquals("hello world", (result as JsonPrimitive).content)
    }

    @Test
    fun `convertToJsonElement should handle null values correctly`() {
        val result = testClient.testConvertToJsonElement("null")

        assertInstanceOf(JsonNull::class.java, result)
    }

    @Test
    fun `convertToJsonElement should handle boolean values correctly`() {
        val trueResult = testClient.testConvertToJsonElement("true")
        val falseResult = testClient.testConvertToJsonElement("false")

        assertInstanceOf(JsonPrimitive::class.java, trueResult)
        assertInstanceOf(JsonPrimitive::class.java, falseResult)
        assertEquals(true, (trueResult as JsonPrimitive).content.toBoolean())
        assertEquals(false, (falseResult as JsonPrimitive).content.toBoolean())
    }

    @Test
    fun `convertToJsonElement should handle integer values correctly`() {
        val result = testClient.testConvertToJsonElement("42")

        assertInstanceOf(JsonPrimitive::class.java, result)
        assertEquals(42, (result as JsonPrimitive).content.toInt())
    }

    @Test
    fun `convertToJsonElement should handle double values correctly`() {
        val result = testClient.testConvertToJsonElement("19.99")

        assertInstanceOf(JsonPrimitive::class.java, result)
        assertEquals(19.99, (result as JsonPrimitive).content.toDouble())
    }

    @Test
    fun `convertToJsonElement should handle simple JSON arrays correctly`() {
        val result = testClient.testConvertToJsonElement("[\"item1\", \"item2\", \"item3\"]")

        assertInstanceOf(JsonArray::class.java, result)
        val array = result as JsonArray
        assertEquals(3, array.size)
        assertEquals("item1", (array[0] as JsonPrimitive).content)
        assertEquals("item2", (array[1] as JsonPrimitive).content)
        assertEquals("item3", (array[2] as JsonPrimitive).content)
    }

    @Test
    fun `convertToJsonElement should handle mixed type JSON arrays correctly`() {
        val result = testClient.testConvertToJsonElement("[\"text\", 123, true]")

        assertInstanceOf(JsonArray::class.java, result)
        val array = result as JsonArray
        assertEquals(3, array.size)
        assertEquals("text", (array[0] as JsonPrimitive).content)
        assertEquals(
            "123",
            (array[1] as JsonPrimitive).content,
        ) // Note: Vert.x JSON converts numbers to strings
        assertEquals(
            "true",
            (array[2] as JsonPrimitive).content,
        ) // Note: Vert.x JSON converts booleans to strings
    }

    @Test
    fun `convertToJsonElement should handle malformed JSON arrays gracefully`() {
        val result = testClient.testConvertToJsonElement("[invalid json")

        assertInstanceOf(JsonPrimitive::class.java, result)
        assertEquals("[invalid json", (result as JsonPrimitive).content)
    }

    @Test
    fun `convertToJsonElement should handle empty arrays correctly`() {
        val result = testClient.testConvertToJsonElement("[]")

        assertInstanceOf(JsonArray::class.java, result)
        val array = result as JsonArray
        assertEquals(0, array.size)
    }

    @Test
    fun `convertToJsonElements should convert all argument types correctly`() {
        val arguments =
            mapOf(
                "stringParam" to "hello",
                "numberParam" to "42",
                "boolParam" to "true",
                "arrayParam" to "[\"a\", \"b\", \"c\"]",
                "nullParam" to "null",
            )

        val result = testClient.testConvertToJsonElements(arguments)

        // Check string parameter
        val stringParam = result["stringParam"]
        assertInstanceOf(JsonPrimitive::class.java, stringParam)
        assertEquals("hello", (stringParam as JsonPrimitive).content)

        // Check number parameter
        val numberParam = result["numberParam"]
        assertInstanceOf(JsonPrimitive::class.java, numberParam)
        assertEquals(42, (numberParam as JsonPrimitive).content.toInt())

        // Check boolean parameter
        val boolParam = result["boolParam"]
        assertInstanceOf(JsonPrimitive::class.java, boolParam)
        assertEquals(true, (boolParam as JsonPrimitive).content.toBoolean())

        // Check array parameter
        val arrayParam = result["arrayParam"]
        assertInstanceOf(JsonArray::class.java, arrayParam)
        val array = arrayParam as JsonArray
        assertEquals(3, array.size)
        assertEquals("a", (array[0] as JsonPrimitive).content)
        assertEquals("b", (array[1] as JsonPrimitive).content)
        assertEquals("c", (array[2] as JsonPrimitive).content)

        // Check null parameter
        val nullParam = result["nullParam"]
        assertInstanceOf(JsonNull::class.java, nullParam)
    }

    @Test
    fun `array conversion should match working example pattern`() {
        // Test the exact pattern used in McpGithubIntegration.kt
        val labelsArray = testClient.testConvertToJsonElement("[\"test\", \"bug\"]")
        val assigneesArray = testClient.testConvertToJsonElement("[\"dcullender\"]")

        // Verify these match the expected JsonArray format
        assertInstanceOf(JsonArray::class.java, labelsArray)
        assertInstanceOf(JsonArray::class.java, assigneesArray)

        val labels = labelsArray as JsonArray
        val assignees = assigneesArray as JsonArray

        assertEquals(2, labels.size)
        assertEquals("test", (labels[0] as JsonPrimitive).content)
        assertEquals("bug", (labels[1] as JsonPrimitive).content)

        assertEquals(1, assignees.size)
        assertEquals("dcullender", (assignees[0] as JsonPrimitive).content)
    }

    private fun createMockToolCall(name: String, arguments: Map<String, String>): ToolCall {
        return toolCall {
            this.name = name
            arguments.forEach { (key, value) -> this.arguments.put(key, value) }
        }
    }
}
