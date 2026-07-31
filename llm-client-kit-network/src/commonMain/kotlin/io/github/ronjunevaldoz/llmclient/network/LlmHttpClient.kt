package io.github.ronjunevaldoz.llmclient.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** Builds a Ktor [HttpClient] preconfigured with JSON content negotiation and request logging. */
public fun createLlmHttpClient(configure: HttpClientConfig<*>.() -> Unit = {}): HttpClient =
    HttpClient {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                },
            )
        }
        install(Logging) {
            level = LogLevel.INFO
        }
        configure()
    }
