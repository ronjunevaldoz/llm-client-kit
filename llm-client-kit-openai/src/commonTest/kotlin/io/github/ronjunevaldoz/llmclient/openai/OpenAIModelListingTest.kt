package io.github.ronjunevaldoz.llmclient.openai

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

class OpenAIModelListingTest {
    @Test
    fun `listModels maps the models list response`() =
        runTest {
            val engine =
                MockEngine { _ ->
                    respond(
                        content = """{"object":"list","data":[{"id":"gpt-4o","created":1234,"owned_by":"openai"}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val client = OpenAIClient(apiKey = "test-key", httpClient = httpClient)

            val models = client.listModels()

            assertEquals(1, models.size)
            assertEquals("gpt-4o", models.first().id)
            assertEquals("openai", models.first().ownedBy)
        }
}
