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
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertTrue

class OpenAIRequestOptionsTest {
    @Test
    fun `topP, stopSequences, and providerOptions all appear in the request body`() =
        runTest {
            var capturedBody = ""
            val engine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"id":"chatcmpl-1","model":"gpt-4o",""" +
                                """"choices":[{"index":0,"message":{"role":"assistant","content":"hi"}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIClient(apiKey = "test-key", httpClient = httpClient)

            client.chat(
                ChatRequest(
                    model = "gpt-4o",
                    messages = listOf(LlmMessage(LlmRole.USER, "hello")),
                    topP = 0.5,
                    stopSequences = listOf("STOP"),
                    providerOptions = buildJsonObject { put("seed", 42) },
                ),
            )

            assertTrue(capturedBody.contains("\"top_p\":0.5"))
            assertTrue(capturedBody.contains("\"stop\":[\"STOP\"]"))
            assertTrue(capturedBody.contains("\"seed\":42"))
        }
}
