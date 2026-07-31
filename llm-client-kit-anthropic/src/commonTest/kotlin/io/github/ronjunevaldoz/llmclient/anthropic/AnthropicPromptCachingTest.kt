package io.github.ronjunevaldoz.llmclient.anthropic

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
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
import kotlin.test.assertTrue

class AnthropicPromptCachingTest {
    @Test
    fun `a cacheBreakpoint system message serializes as a text block with cache_control`() =
        runTest {
            var capturedBody = ""
            val engine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"id":"msg_1","model":"claude-3-5-sonnet","role":"assistant",""" +
                                """"content":[{"type":"text","text":"hi"}]}""",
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
                            LlmMessage(LlmRole.SYSTEM, "a very long static system prompt", cacheBreakpoint = true),
                            LlmMessage(LlmRole.USER, "hello"),
                        ),
                ),
            )

            assertTrue(capturedBody.contains("\"cache_control\":{\"type\":\"ephemeral\"}"))
            assertTrue(capturedBody.contains("\"system\":[{"))
        }

    @Test
    fun `a cacheBreakpoint user message wraps plain text with cache_control`() =
        runTest {
            var capturedBody = ""
            val engine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"id":"msg_2","model":"claude-3-5-sonnet","role":"assistant",""" +
                                """"content":[{"type":"text","text":"hi"}]}""",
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
                            LlmMessage(LlmRole.USER, "a large static block of context", cacheBreakpoint = true),
                        ),
                ),
            )

            assertTrue(capturedBody.contains("\"cache_control\":{\"type\":\"ephemeral\"}"))
        }
}
