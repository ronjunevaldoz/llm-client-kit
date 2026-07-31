package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.TranscriptionRequest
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

class OpenAIAudioClientTest {
    @Test
    fun `transcribe maps the response text`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content = """{"text":"hello world"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIAudioClient(apiKey = "test-key", httpClient = httpClient)

            val result =
                client.transcribe(
                    TranscriptionRequest(
                        audio = byteArrayOf(1, 2, 3),
                        filename = "clip.mp3",
                        mimeType = "audio/mpeg",
                        model = "whisper-1",
                    ),
                )

            assertEquals("hello world", result.text)
        }
}
