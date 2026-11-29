package io.github.ronjunevaldoz.llmclient.gemini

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
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Mocked SSE streaming tests for [GeminiClient], JVM-only: Ktor's MockEngine doesn't reliably
 * emulate chunked/SSE response bodies on JS and Kotlin/Native targets (matching
 * `OpenAIOllamaStreamingTest`).
 */
class GeminiStreamingTest {
    @Test
    fun chatStreamEmitsTextAndToolCallDeltas() =
        runTest {
            val ssePayload =
                listOf(
                    """data: {"candidates":[{"content":{"role":"model","parts":[{"text":"Hello "}]}}]}""",
                    """data: {"candidates":[{"content":{"role":"model","parts":[""" +
                        """{"text":"world"},{"functionCall":{"name":"save","args":{}}}]}}]}""",
                ).joinToString("\n\n") + "\n"
            val engine =
                MockEngine { _ ->
                    respond(
                        content = ssePayload,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "text/event-stream"),
                    )
                }
            val httpClient =
                HttpClient(engine) {
                    install(ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }
            val client = GeminiClient(apiKey = "gem-key", httpClient = httpClient)

            val chunks =
                client
                    .chatStream(
                        ChatRequest(
                            model = "gemini-2.5-flash",
                            messages = listOf(LlmMessage(LlmRole.USER, "Hi")),
                        ),
                    ).toList()

            assertEquals("Hello world", chunks.joinToString("") { it.delta })
            val toolDelta = chunks.firstNotNullOfOrNull { it.toolCallDelta }
            assertEquals("save", toolDelta?.name)
            assertTrue(chunks.last().done)
        }
}
