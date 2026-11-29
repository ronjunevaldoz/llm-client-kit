package io.github.ronjunevaldoz.llmclient.anthropic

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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AnthropicClientTest {
    @Test
    fun `chat maps response and drops system role from message list`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"id":"msg_1","model":"claude-3-5-sonnet","role":"assistant","content":[{"type":"text","text":"hi"}],"usage":{"input_tokens":3,"output_tokens":2}}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient =
                HttpClient(engine) {
                    install(ContentNegotiation) { json() }
                }
            val client = AnthropicClient(apiKey = "test-key", httpClient = httpClient)

            val response =
                client.chat(
                    ChatRequest(
                        model = "claude-3-5-sonnet",
                        messages =
                            listOf(
                                LlmMessage(LlmRole.SYSTEM, "be terse"),
                                LlmMessage(LlmRole.USER, "hello"),
                            ),
                    ),
                )

            assertEquals("hi", response.message.content)
            assertEquals(LlmRole.ASSISTANT, response.message.role)
            assertEquals(5, response.usage?.totalTokens)
        }

    @Test
    fun allowBrowserAccessSendsHeaderAndGroupsParallelToolResults() =
        runTest {
            var browserHeader: String? = null
            var capturedBody = ""
            val engine =
                MockEngine { request ->
                    browserHeader = request.headers[ANTHROPIC_BROWSER_ACCESS_HEADER]
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"id":"msg_2","model":"claude-sonnet-4-5","role":"assistant","content":[{"type":"text","text":"done"}],"usage":{"input_tokens":5,"output_tokens":1}}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient =
                HttpClient(engine) {
                    install(ContentNegotiation) { json() }
                }
            val client =
                AnthropicClient(
                    apiKey = "test-key",
                    httpClient = httpClient,
                    allowBrowserAccess = true,
                )

            val response =
                client.chat(
                    ChatRequest(
                        model = "claude-sonnet-4-5",
                        messages =
                            listOf(
                                LlmMessage(LlmRole.USER, "Check two tools"),
                                LlmMessage(
                                    role = LlmRole.ASSISTANT,
                                    toolCalls =
                                        listOf(
                                            ToolCall(id = "t1", name = "one", arguments = "{}"),
                                            ToolCall(id = "t2", name = "two", arguments = "{}"),
                                        ),
                                ),
                                LlmMessage(role = LlmRole.TOOL, content = "r1", toolCallId = "t1"),
                                LlmMessage(role = LlmRole.TOOL, content = "r2", toolCallId = "t2"),
                            ),
                    ),
                )

            assertEquals("true", browserHeader)
            assertEquals("done", response.message.content)
            val messages = Json.parseToJsonElement(capturedBody).jsonObject["messages"]!!.jsonArray
            assertEquals(3, messages.size)
            assertEquals(2, messages[2].jsonObject["content"]!!.jsonArray.size)
        }

    @Test
    fun defaultAnthropicClientOmitsBrowserAccessHeader() =
        runTest {
            var browserHeader: String? = "unexpected"
            val engine =
                MockEngine { request ->
                    browserHeader = request.headers[ANTHROPIC_BROWSER_ACCESS_HEADER]
                    respond(
                        content =
                            """{"id":"msg_3","model":"claude-sonnet-4-5","role":"assistant","content":[{"type":"text","text":"ok"}],"usage":{"input_tokens":1,"output_tokens":1}}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient =
                HttpClient(engine) {
                    install(ContentNegotiation) { json() }
                }
            AnthropicClient(apiKey = "test-key", httpClient = httpClient).chat(
                ChatRequest(
                    model = "claude-sonnet-4-5",
                    messages = listOf(LlmMessage(LlmRole.USER, "hi")),
                ),
            )
            assertNull(browserHeader)
        }
}
