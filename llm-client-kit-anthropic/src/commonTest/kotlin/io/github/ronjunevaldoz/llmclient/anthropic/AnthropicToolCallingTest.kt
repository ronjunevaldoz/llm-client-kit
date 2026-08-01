package io.github.ronjunevaldoz.llmclient.anthropic

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolCall
import io.github.ronjunevaldoz.llmclient.ToolDefinition
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnthropicToolCallingTest {
    @Test
    fun `chat maps a tool_use content block to a ToolCall`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"id":"msg_1","model":"claude-3-5-sonnet","role":"assistant","content":[{"type":"tool_use","id":"toolu_1","name":"get_weather","input":{"city":"Manila"}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = AnthropicClient(apiKey = "test-key", httpClient = httpClient)

            val response =
                client.chat(
                    ChatRequest(
                        model = "claude-3-5-sonnet",
                        messages = listOf(LlmMessage(LlmRole.USER, "weather in manila?")),
                        tools =
                            listOf(
                                ToolDefinition(
                                    name = "get_weather",
                                    description = "Get current weather",
                                    parameters = buildJsonObject { put("type", "object") },
                                ),
                            ),
                    ),
                )

            val toolCall = response.message.toolCalls?.first()
            assertEquals("toolu_1", toolCall?.id)
            assertEquals("get_weather", toolCall?.name)
        }

    @Test
    fun `tool result message serializes as a user message with a tool_result block`() =
        runTest {
            var capturedBody = ""
            val engine =
                MockEngine { request ->
                    capturedBody = (request.body as io.ktor.http.content.TextContent).text
                    respond(
                        content =
                            """{"id":"msg_2","model":"claude-3-5-sonnet","role":"assistant",""" +
                                """"content":[{"type":"text","text":"72F and sunny"}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = AnthropicClient(apiKey = "test-key", httpClient = httpClient)

            client.chat(
                ChatRequest(
                    model = "claude-3-5-sonnet",
                    messages =
                        listOf(
                            LlmMessage(LlmRole.USER, "weather in manila?"),
                            LlmMessage(LlmRole.ASSISTANT, toolCalls = listOf(ToolCall("toolu_1", "get_weather", "{}"))),
                            LlmMessage(LlmRole.TOOL, content = "72F and sunny", toolCallId = "toolu_1"),
                        ),
                ),
            )

            assertTrue(capturedBody.contains("\"type\":\"tool_result\""))
            assertTrue(capturedBody.contains("\"tool_use_id\":\"toolu_1\""))
        }
}
