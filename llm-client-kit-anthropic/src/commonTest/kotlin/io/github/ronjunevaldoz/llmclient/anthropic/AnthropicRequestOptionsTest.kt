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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertTrue

class AnthropicRequestOptionsTest {
    @Test
    fun `topP, stopSequences, and providerOptions all appear in the request body`() =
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
                    messages = listOf(LlmMessage(LlmRole.USER, "hello")),
                    topP = 0.5,
                    stopSequences = listOf("STOP"),
                    providerOptions = buildJsonObject { put("metadata", buildJsonObject { put("user_id", "u1") }) },
                ),
            )

            assertTrue(capturedBody.contains("\"top_p\":0.5"))
            assertTrue(capturedBody.contains("\"stop_sequences\":[\"STOP\"]"))
            assertTrue(capturedBody.contains("\"user_id\":\"u1\""))
        }
}
