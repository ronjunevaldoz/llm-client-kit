package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.FileUploadRequest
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

class OpenAIFilesClientTest {
    @Test
    fun `uploadFile maps the response`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"id":"file-abc","filename":"data.jsonl","bytes":100,""" +
                                """"purpose":"batch","created_at":1234}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIFilesClient(apiKey = "test-key", httpClient = httpClient)

            val file =
                client.uploadFile(
                    FileUploadRequest(
                        filename = "data.jsonl",
                        content = "{}".encodeToByteArray(),
                        mimeType = "application/jsonl",
                        purpose = "batch",
                    ),
                )

            assertEquals("file-abc", file.id)
            assertEquals("batch", file.purpose)
        }
}
