package io.github.ronjunevaldoz.llmclient.anthropic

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

class AnthropicFilesClientTest {
    @Test
    fun `uploadFile maps the response`() =
        runTest {
            var capturedBetaHeader: String? = null
            val engine =
                MockEngine { request ->
                    capturedBetaHeader = request.headers["anthropic-beta"]
                    respond(
                        content =
                            """{"id":"file_abc","filename":"doc.pdf","size_bytes":200,""" +
                                """"mime_type":"application/pdf"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = AnthropicFilesClient(apiKey = "test-key", httpClient = httpClient)

            val file =
                client.uploadFile(
                    FileUploadRequest(
                        filename = "doc.pdf",
                        content = byteArrayOf(1, 2, 3),
                        mimeType = "application/pdf",
                    ),
                )

            assertEquals("file_abc", file.id)
            assertEquals("files-api-2025-04-14", capturedBetaHeader)
        }
}
