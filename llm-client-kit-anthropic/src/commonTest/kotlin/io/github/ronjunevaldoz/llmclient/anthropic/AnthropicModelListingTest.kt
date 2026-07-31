package io.github.ronjunevaldoz.llmclient.anthropic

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

class AnthropicModelListingTest {
    @Test
    fun `listModels maps the models list response`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"data":[{"id":"claude-3-5-sonnet-20241022","display_name":"Claude 3.5 Sonnet",""" +
                                """"created_at":"2024-10-22T00:00:00Z"}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = AnthropicClient(apiKey = "test-key", httpClient = httpClient)

            val models = client.listModels()

            assertEquals(1, models.size)
            assertEquals("claude-3-5-sonnet-20241022", models.first().id)
            assertEquals("Claude 3.5 Sonnet", models.first().ownedBy)
        }
}
