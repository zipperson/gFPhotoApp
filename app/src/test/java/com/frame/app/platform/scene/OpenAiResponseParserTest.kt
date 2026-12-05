package com.frame.app.platform.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
class OpenAiResponseParserTest {

    private val parser = OpenAiResponseParser()

    @Test
    fun parse_structuredJsonContent() {
        val response = """
            {"choices":[{"message":{"content":"{\"cameraMovement\":\"Step back\",\"lighting\":\"Turn toward the window\",\"background\":\"Shift left for the doorway\",\"overall\":\"Nice full-body setup\"}"}}]}
        """.trimIndent()
        val advice = parser.parse(response)!!
        assertEquals("Step back", advice.cameraMovement)
        assertEquals("Turn toward the window", advice.lighting)
        assertEquals("Shift left for the doorway", advice.background)
        assertEquals("Nice full-body setup", advice.overall)
    }

    @Test
    fun parse_plainTextContent_fallsBackToOverall() {
        val response = """
            {"choices":[{"message":{"content":"Just step back a little."}}]}
        """.trimIndent()
        val advice = parser.parse(response)!!
        assertNull(advice.cameraMovement)
        assertEquals("Just step back a little.", advice.overall)
    }

    @Test
    fun parse_missingChoices_returnsNull() {
        assertNull(parser.parse("""{"error":"bad"}"""))
    }

    @Test
    fun parse_garbage_returnsNull() {
        assertNull(parser.parse("not json at all"))
    }

    @Test
    fun parse_nullStringFieldsTreatedAsAbsent() {
        val response = """
            {"choices":[{"message":{"content":"{\"cameraMovement\":\"\",\"overall\":\"Good\"}"}}]}
        """.trimIndent()
        val advice = parser.parse(response)!!
        assertNull(advice.cameraMovement) // blank -> null
        assertEquals("Good", advice.overall)
    }

    @Test
    fun parse_targetObject_populatesSuggestedTarget() {
        val response = """
            {"choices":[{"message":{"content":"{\"overall\":\"ok\",\"target\":{\"left\":0.2,\"top\":0.3,\"right\":0.5,\"bottom\":0.95}}"}}]}
        """.trimIndent()
        val t = parser.parse(response)!!.suggestedTarget!!
        assertEquals(0.2f, t.left, 1e-4f)
        assertEquals(0.3f, t.top, 1e-4f)
        assertEquals(0.5f, t.right, 1e-4f)
        assertEquals(0.95f, t.bottom, 1e-4f)
    }

    @Test
    fun parse_invertedTarget_isRejected() {
        val response = """
            {"choices":[{"message":{"content":"{\"overall\":\"ok\",\"target\":{\"left\":0.8,\"top\":0.3,\"right\":0.2,\"bottom\":0.95}}"}}]}
        """.trimIndent()
        assertNull(parser.parse(response)!!.suggestedTarget)
    }

    @Test
    fun parse_noTarget_isNull() {
        val response = """
            {"choices":[{"message":{"content":"{\"overall\":\"ok\"}"}}]}
        """.trimIndent()
        assertNull(parser.parse(response)!!.suggestedTarget)
    }
}
