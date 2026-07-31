package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.EmbeddingRequest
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

class OpenAIEmbeddingClientTest {
    @Test
    fun `embed maps response embeddings in index order`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"model":"text-embedding-3-small","data":[""" +
                                """{"embedding":[0.2,0.3],"index":1},{"embedding":[0.1,0.2],"index":0}""" +
                                """],"usage":{"prompt_tokens":4,"total_tokens":4}}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIEmbeddingClient(apiKey = "test-key", httpClient = httpClient)

            val response = client.embed(EmbeddingRequest(model = "text-embedding-3-small", input = listOf("a", "b")))

            assertEquals(listOf(listOf(0.1, 0.2), listOf(0.2, 0.3)), response.embeddings)
            assertEquals(4, response.usage?.totalTokens)
        }
}
