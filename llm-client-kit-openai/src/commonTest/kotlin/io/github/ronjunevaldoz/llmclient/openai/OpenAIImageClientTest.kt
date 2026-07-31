package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.GeneratedImage
import io.github.ronjunevaldoz.llmclient.ImageGenerationRequest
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

class OpenAIImageClientTest {
    @Test
    fun `generateImages maps url-form response`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content = """{"data":[{"url":"https://example.com/cat.png"}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIImageClient(apiKey = "test-key", httpClient = httpClient)

            val images = client.generateImages(ImageGenerationRequest(prompt = "a cat"))

            assertEquals(listOf(GeneratedImage.Url("https://example.com/cat.png")), images)
        }
}
