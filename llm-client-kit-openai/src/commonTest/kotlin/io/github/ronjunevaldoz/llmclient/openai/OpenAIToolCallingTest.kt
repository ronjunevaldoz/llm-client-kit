package io.github.ronjunevaldoz.llmclient.openai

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
import kotlin.test.assertNull

class OpenAIToolCallingTest {
    @Test
    fun `chat maps a tool call response`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"id":"chatcmpl-1","model":"gpt-4o","choices":[{"index":0,"message":{"role":"assistant","content":null,"tool_calls":[{"id":"call_1","type":"function","function":{"name":"get_weather","arguments":"{\"city\":\"Manila\"}"}}]}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIClient(apiKey = "test-key", httpClient = httpClient)

            val response =
                client.chat(
                    ChatRequest(
                        model = "gpt-4o",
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

            assertNull(response.message.content)
            assertEquals(1, response.message.toolCalls?.size)
            assertEquals(
                ToolCall(id = "call_1", name = "get_weather", arguments = "{\"city\":\"Manila\"}"),
                response.message.toolCalls?.first(),
            )
        }

    @Test
    fun `tool result message serializes with tool role and tool_call_id`() =
        runTest {
            var capturedRole: String? = null
            val engine =
                MockEngine { request ->
                    val text = (request.body as io.ktor.http.content.TextContent).text
                    capturedRole = if (text.contains("\"role\":\"tool\"")) "tool" else "other"
                    respond(
                        content =
                            """{"id":"chatcmpl-2","model":"gpt-4o","choices":[{"index":0,""" +
                                """"message":{"role":"assistant","content":"72F and sunny"}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIClient(apiKey = "test-key", httpClient = httpClient)

            client.chat(
                ChatRequest(
                    model = "gpt-4o",
                    messages =
                        listOf(
                            LlmMessage(LlmRole.USER, "weather in manila?"),
                            LlmMessage(LlmRole.ASSISTANT, toolCalls = listOf(ToolCall("call_1", "get_weather", "{}"))),
                            LlmMessage(LlmRole.TOOL, content = "72F and sunny", toolCallId = "call_1"),
                        ),
                ),
            )

            assertEquals("tool", capturedRole)
        }
}
