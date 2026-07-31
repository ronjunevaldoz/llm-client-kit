package io.github.ronjunevaldoz.llmclient.anthropic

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

class AnthropicVisionTest {
    @Test
    fun `base64 image content part serializes as an image block with a base64 source`() =
        runTest {
            var capturedBody = ""
            val engine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"id":"msg_1","model":"claude-3-5-sonnet","role":"assistant",""" +
                                """"content":[{"type":"text","text":"a cat"}]}""",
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
                            LlmMessage(
                                role = LlmRole.USER,
                                contentParts =
                                    listOf(
                                        ContentPart.Text("what is this?"),
                                        ContentPart.Image(ImageSource.Base64(mediaType = "image/png", data = "abc123")),
                                    ),
                            ),
                        ),
                ),
            )

            assertTrue(capturedBody.contains("\"type\":\"image\""))
            assertTrue(capturedBody.contains("\"type\":\"base64\""))
            assertTrue(capturedBody.contains("\"media_type\":\"image/png\""))
        }
}
