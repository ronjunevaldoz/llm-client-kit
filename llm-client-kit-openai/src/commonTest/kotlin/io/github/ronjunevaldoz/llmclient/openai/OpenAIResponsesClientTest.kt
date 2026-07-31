package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolCall
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenAIResponsesClientTest {
    @Test
    fun `chat maps a text message from output items`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"id":"resp_1","model":"gpt-4o","output":[{"type":"message",""" +
                                """"content":[{"type":"output_text","text":"hi there"}]}],""" +
                                """"usage":{"input_tokens":1,"output_tokens":2,"total_tokens":3}}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIResponsesClient(apiKey = "test-key", httpClient = httpClient)

            val response =
                client.chat(ChatRequest(model = "gpt-4o", messages = listOf(LlmMessage(LlmRole.USER, "hello"))))

            assertEquals("hi there", response.message.content)
            assertEquals(3, response.usage?.totalTokens)
        }

    @Test
    fun `chat maps a function_call output item to a ToolCall`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"id":"resp_2","model":"gpt-4o","output":[{"type":"function_call",""" +
                                """"call_id":"call_1","name":"get_weather","arguments":"{}"}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIResponsesClient(apiKey = "test-key", httpClient = httpClient)

            val response =
                client.chat(ChatRequest(model = "gpt-4o", messages = listOf(LlmMessage(LlmRole.USER, "weather?"))))

            assertEquals(
                ToolCall(id = "call_1", name = "get_weather", arguments = "{}"),
                response.message.toolCalls?.first(),
            )
        }

    @Test
    fun `a tool result message serializes as a function_call_output input item`() =
        runTest {
            var capturedBody = ""
            val engine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content = """{"id":"resp_3","model":"gpt-4o","output":[]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIResponsesClient(apiKey = "test-key", httpClient = httpClient)

            client.chat(
                ChatRequest(
                    model = "gpt-4o",
                    messages =
                        listOf(
                            LlmMessage(LlmRole.USER, "weather?"),
                            LlmMessage(LlmRole.ASSISTANT, toolCalls = listOf(ToolCall("call_1", "get_weather", "{}"))),
                            LlmMessage(LlmRole.TOOL, content = "72F", toolCallId = "call_1"),
                        ),
                ),
            )

            assertTrue(capturedBody.contains("\"type\":\"function_call_output\""))
            assertTrue(capturedBody.contains("\"call_id\":\"call_1\""))
        }
}
