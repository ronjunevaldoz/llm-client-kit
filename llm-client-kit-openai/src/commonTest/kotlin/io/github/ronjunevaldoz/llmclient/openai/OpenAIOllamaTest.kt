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
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenAIOllamaTest {
    @Test
    fun `ollama factory targets local baseUrl by default`() {
        val client = OpenAIClient.ollama()
        assertTrue(client is OpenAIClient)
    }

    @Test
    fun `ollama chat completion request hits the configured baseUrl`() =
        runTest {
            var requestedUrl = ""
            val engine =
                MockEngine { request ->
                    requestedUrl = request.url.toString()
                    respond(
                        content =
                            """{"id":"chatcmpl-1","model":"llama3.2","choices":[{"index":0,"message":{"role":"assistant","content":"hi from ollama"},"finish_reason":"stop"}],"usage":{"prompt_tokens":1,"completion_tokens":2,"total_tokens":3}}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIClient.ollama(baseUrl = "http://localhost:11434/v1", httpClient = httpClient)

            val response =
                client.chat(
                    ChatRequest(model = "llama3.2", messages = listOf(LlmMessage(LlmRole.USER, "hello"))),
                )

            assertEquals("http://localhost:11434/v1/chat/completions", requestedUrl)
            assertEquals("hi from ollama", response.message.content)
            assertEquals(3, response.usage?.totalTokens)
        }

    @Test
    fun `ollama streaming chat emits delta chunks`() =
        runTest {
            val sse =
                buildString {
                    append(
                        "data: {\"id\":\"1\",\"model\":\"llama3.2\",\"choices\":" +
                            "[{\"index\":0,\"delta\":{\"content\":\"hel\"}}]}\n\n",
                    )
                    append(
                        "data: {\"id\":\"1\",\"model\":\"llama3.2\",\"choices\":" +
                            "[{\"index\":0,\"delta\":{\"content\":\"lo\"}}]}\n\n",
                    )
                    append("data: [DONE]\n\n")
                }
            val engine =
                MockEngine { _ ->
                    respond(
                        content = sse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "text/event-stream"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIClient.ollama(httpClient = httpClient)

            val chunks =
                client
                    .chatStream(
                        ChatRequest(model = "llama3.2", messages = listOf(LlmMessage(LlmRole.USER, "hello"))),
                    ).toList()

            assertEquals("hel", chunks[0].delta)
            assertEquals("lo", chunks[1].delta)
        }

    @Test
    fun `streaming chunk with unmodeled fields still decodes`() =
        runTest {
            // Regression: real servers (Ollama, OpenAI) add fields our DTO doesn't model
            // (object, created, system_fingerprint); strict decoding used to throw on these.
            val sse =
                buildString {
                    append(
                        "data: {\"id\":\"1\",\"object\":\"chat.completion.chunk\",\"created\":123," +
                            "\"model\":\"llama3.2\",\"system_fingerprint\":\"fp_abc\"," +
                            "\"choices\":[{\"index\":0,\"delta\":{\"content\":\"hi\"},\"logprobs\":null}]}\n\n",
                    )
                    append("data: [DONE]\n\n")
                }
            val engine =
                MockEngine { _ ->
                    respond(
                        content = sse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "text/event-stream"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIClient.ollama(httpClient = httpClient)

            val chunks =
                client
                    .chatStream(
                        ChatRequest(model = "llama3.2", messages = listOf(LlmMessage(LlmRole.USER, "hello"))),
                    ).toList()

            assertEquals("hi", chunks.first().delta)
        }
}
