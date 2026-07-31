package io.github.ronjunevaldoz.llmclient.anthropic

import io.github.ronjunevaldoz.llmclient.BatchRequestItem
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
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AnthropicBatchClientTest {
    @Test
    fun `createBatch maps the batch response`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"id":"msgbatch_1","processing_status":"in_progress",""" +
                                """"request_counts":{"processing":1,"succeeded":0,"errored":0,"canceled":0,"expired":0}}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = AnthropicBatchClient(apiKey = "test-key", httpClient = httpClient)

            val batch =
                client.createBatch(
                    listOf(
                        BatchRequestItem(
                            customId = "req-1",
                            request =
                                ChatRequest(
                                    model = "claude-3-5-sonnet",
                                    messages = listOf(LlmMessage(LlmRole.USER, "hi")),
                                ),
                        ),
                    ),
                )

            assertEquals("msgbatch_1", batch.id)
            assertEquals("in_progress", batch.status)
            assertEquals(1, batch.requestCounts?.total)
        }
}
