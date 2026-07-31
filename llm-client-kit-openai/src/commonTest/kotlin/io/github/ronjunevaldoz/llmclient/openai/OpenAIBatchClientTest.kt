package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.BatchRequestItem
import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class OpenAIBatchClientTest {
    @Test
    fun `createBatch uploads a jsonl file then creates the batch`() =
        runTest {
            val engine =
                MockEngine { request ->
                    when {
                        request.url.encodedPath.endsWith("/files") ->
                            respond(
                                content = """{"id":"file-1","filename":"batch.jsonl"}""",
                                status = HttpStatusCode.OK,
                                headers = headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        request.url.encodedPath.endsWith("/batches") && request.method == HttpMethod.Post ->
                            respond(
                                content =
                                    """{"id":"batch_1","status":"validating",""" +
                                        """"request_counts":{"total":1,"completed":0,"failed":0}}""",
                                status = HttpStatusCode.OK,
                                headers = headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        else -> error("unexpected request: ${request.url}")
                    }
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIBatchClient(apiKey = "test-key", httpClient = httpClient)

            val batch =
                client.createBatch(
                    listOf(
                        BatchRequestItem(
                            customId = "req-1",
                            request = ChatRequest(model = "gpt-4o", messages = listOf(LlmMessage(LlmRole.USER, "hi"))),
                        ),
                    ),
                )

            assertEquals("batch_1", batch.id)
            assertEquals("validating", batch.status)
            assertEquals(1, batch.requestCounts?.total)
        }
}
