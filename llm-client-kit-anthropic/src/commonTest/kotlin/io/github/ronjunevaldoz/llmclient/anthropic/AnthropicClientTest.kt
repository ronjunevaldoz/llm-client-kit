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
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
