package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ContentPart
import io.github.ronjunevaldoz.llmclient.ImageSource
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertTrue

class OpenAIVisionTest {
    @Test
    fun `image content part serializes as an image_url block`() =
        runTest {
            var capturedBody = ""
            val engine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"id":"chatcmpl-1","model":"gpt-4o","choices":[{"index":0,""" +
                                """"message":{"role":"assistant","content":"a cat"}}]}""",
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
                            LlmMessage(
                                role = LlmRole.USER,
                                contentParts =
                                    listOf(
                                        ContentPart.Text("what is this?"),
                                        ContentPart.Image(ImageSource.Url("https://example.com/cat.png")),
                                    ),
                            ),
                        ),
                ),
            )

            assertTrue(capturedBody.contains("\"type\":\"image_url\""))
            assertTrue(capturedBody.contains("https://example.com/cat.png"))
        }
}
