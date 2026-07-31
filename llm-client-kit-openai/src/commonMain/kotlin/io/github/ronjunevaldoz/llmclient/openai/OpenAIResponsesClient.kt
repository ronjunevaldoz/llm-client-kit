package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ChatResponse
import io.github.ronjunevaldoz.llmclient.LlmClient
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.StreamChunk
import io.github.ronjunevaldoz.llmclient.network.createLlmHttpClient
import io.github.ronjunevaldoz.llmclient.network.sseDataPayloads
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json

private val streamEventJson = Json { ignoreUnknownKeys = true }

/**
 * [LlmClient] backed by OpenAI's Responses API (`/v1/responses`) — the successor to Chat
 * Completions. Supports text and tool calling; vision content parts are not mapped.
 */
public class OpenAIResponsesClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.openai.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : LlmClient {
    override suspend fun chat(request: ChatRequest): ChatResponse =
        runCatching {
            val response =
                httpClient.post("$baseUrl/responses") {
                    bearerAuth(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(request.toResponsesRequestJson(stream = false))
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIResponsesResponseDto>().toChatResponse()
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override fun chatStream(request: ChatRequest): Flow<StreamChunk> =
        flow {
            httpClient
                .preparePost("$baseUrl/responses") {
                    bearerAuth(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(request.toResponsesRequestJson(stream = true))
                }.execute { response ->
                    if (!response.status.isSuccess()) {
                        throw LlmError.ApiError(response.status.value, response.bodyAsText())
                    }
                    sseDataPayloads(response.bodyAsChannel()).collect { payload ->
                        val event =
                            runCatching {
                                streamEventJson.decodeFromString<OpenAIResponsesStreamEventDto>(
                                    payload,
                                )
                            }.getOrNull()
                        event?.toStreamChunks()?.forEach { emit(it) }
                    }
                }
        }
}
