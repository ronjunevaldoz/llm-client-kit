package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ChatResponse
import io.github.ronjunevaldoz.llmclient.LlmClient
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.ModelInfo
import io.github.ronjunevaldoz.llmclient.ModelListingClient
import io.github.ronjunevaldoz.llmclient.StreamChunk
import io.github.ronjunevaldoz.llmclient.ToolCallDelta
import io.github.ronjunevaldoz.llmclient.network.createLlmHttpClient
import io.github.ronjunevaldoz.llmclient.network.sseDataPayloads
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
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

private val streamChunkJson = Json { ignoreUnknownKeys = true }

/** [LlmClient] backed by OpenAI's official chat completions REST API. */
public class OpenAIClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.openai.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : LlmClient,
    ModelListingClient {
    /** Factory helpers for building [OpenAIClient] instances against OpenAI-compatible servers. */
    public companion object {
        /**
         * Builds an [OpenAIClient] pointed at a local Ollama instance's OpenAI-compatible
         * endpoint. Ollama accepts any non-empty bearer token, so [apiKey] is a placeholder.
         */
        public fun ollama(
            baseUrl: String = "http://localhost:11434/v1",
            apiKey: String = "ollama",
            httpClient: HttpClient = createLlmHttpClient(),
        ): OpenAIClient = OpenAIClient(apiKey = apiKey, baseUrl = baseUrl, httpClient = httpClient)
    }

    override suspend fun listModels(): List<ModelInfo> =
        runCatching {
            val response =
                httpClient.get("$baseUrl/models") {
                    bearerAuth(apiKey)
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIModelListResponseDto>().data.map {
                ModelInfo(id = it.id, ownedBy = it.ownedBy, createdAt = it.created?.toString())
            }
        }.getOrElse { throwable ->
            throw throwable.toLlmError()
        }

    override suspend fun chat(request: ChatRequest): ChatResponse =
        runCatching {
            val response =
                httpClient.post("$baseUrl/chat/completions") {
                    bearerAuth(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(request.toRequestJson(stream = false))
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIChatResponseDto>().toChatResponse()
        }.getOrElse { throwable ->
            throw throwable.toLlmError()
        }

    override fun chatStream(request: ChatRequest): Flow<StreamChunk> =
        flow {
            httpClient
                .preparePost("$baseUrl/chat/completions") {
                    bearerAuth(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(request.toRequestJson(stream = true))
                }.execute { response ->
                    if (!response.status.isSuccess()) {
                        throw LlmError.ApiError(response.status.value, response.bodyAsText())
                    }
                    sseDataPayloads(response.bodyAsChannel()).collect { payload ->
                        if (payload == "[DONE]") {
                            emit(StreamChunk(delta = "", done = true))
                        } else {
                            val chunk = streamChunkJson.decodeFromString<OpenAIChatResponseDto>(payload)
                            val delta = chunk.choices.firstOrNull()?.delta
                            val content = delta?.content
                            if (!content.isNullOrEmpty()) {
                                emit(StreamChunk(delta = content, done = false))
                            }
                            delta?.toolCalls?.forEach { call ->
                                emit(
                                    StreamChunk(
                                        delta = "",
                                        done = false,
                                        toolCallDelta =
                                            ToolCallDelta(
                                                index = call.index ?: 0,
                                                id = call.id,
                                                name = call.function.name,
                                                argumentsDelta = call.function.arguments,
                                            ),
                                    ),
                                )
                            }
                        }
                    }
                }
        }
}
