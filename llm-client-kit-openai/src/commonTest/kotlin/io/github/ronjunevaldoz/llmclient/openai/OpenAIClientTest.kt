package io.github.ronjunevaldoz.llmclient.openai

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

class OpenAIClientTest {
    @Test
    fun `chat maps response to ChatResponse`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"id":"chatcmpl-1","model":"gpt-4o","choices":[{"index":0,"message":{"role":"assistant","content":"hi"},"finish_reason":"stop"}],"usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient =
                HttpClient(engine) {
                    install(ContentNegotiation) { json() }
                }
            val client = OpenAIClient(apiKey = "test-key", httpClient = httpClient)

            val response =
                client.chat(
                    ChatRequest(model = "gpt-4o", messages = listOf(LlmMessage(LlmRole.USER, "hello"))),
                )

            assertEquals("chatcmpl-1", response.id)
            assertEquals("hi", response.message.content)
            assertEquals(LlmRole.ASSISTANT, response.message.role)
            assertEquals(2, response.usage?.totalTokens)
        }
}
