package io.github.ronjunevaldoz.llmclient.anthropic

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
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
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

internal const val ANTHROPIC_VERSION = "2023-06-01"
internal const val ANTHROPIC_BROWSER_ACCESS_HEADER = "anthropic-dangerous-direct-browser-access"
internal const val DEFAULT_MAX_TOKENS = 1024

/** [LlmClient] backed by Anthropic's official Messages REST API. */
public class AnthropicClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.anthropic.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
    private val allowBrowserAccess: Boolean = false,
) : LlmClient,
    ModelListingClient {
    override suspend fun listModels(): List<ModelInfo> =
        runCatching {
            val response =
                httpClient.get("$baseUrl/models") {
                    header("x-api-key", apiKey)
                    header("anthropic-version", ANTHROPIC_VERSION)
                    if (allowBrowserAccess) {
                        header(ANTHROPIC_BROWSER_ACCESS_HEADER, "true")
                    }
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<AnthropicModelListResponseDto>().data.map {
                ModelInfo(id = it.id, ownedBy = it.displayName, createdAt = it.createdAt)
            }
        }.getOrElse { throwable ->
            throw throwable.toLlmError()
        }

    /** Counts the input tokens [request] would consume, without generating a completion. */
    public suspend fun countTokens(request: ChatRequest): Int =
        runCatching {
            val response =
                httpClient.post("$baseUrl/messages/count_tokens") {
                    anthropicHeaders(apiKey, allowBrowserAccess)
                    setBody(request.toCountTokensDto())
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<AnthropicCountTokensResponseDto>().inputTokens
        }.getOrElse { throwable ->
            throw throwable.toLlmError()
        }

    override suspend fun chat(request: ChatRequest): ChatResponse =
        runCatching {
            val response =
                httpClient.post("$baseUrl/messages") {
                    anthropicHeaders(apiKey, allowBrowserAccess)
                    setBody(request.toRequestJson(stream = false))
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<AnthropicResponseDto>().toChatResponse()
        }.getOrElse { throwable ->
            throw throwable.toLlmError()
        }

    override fun chatStream(request: ChatRequest): Flow<StreamChunk> =
        flow {
            httpClient
                .preparePost("$baseUrl/messages") {
                    anthropicHeaders(apiKey, allowBrowserAccess)
                    setBody(request.toRequestJson(stream = true))
                }.execute { response ->
                    if (!response.status.isSuccess()) {
                        throw LlmError.ApiError(response.status.value, response.bodyAsText())
                    }
                    sseDataPayloads(response.bodyAsChannel()).collect { payload ->
                        val event = runCatching { Json.decodeFromString<AnthropicStreamEventDto>(payload) }.getOrNull()
                        when (event?.type) {
                            "content_block_start" -> {
                                val block = event.contentBlock
                                if (block?.type == "tool_use") {
                                    emit(
                                        StreamChunk(
                                            delta = "",
                                            done = false,
                                            toolCallDelta =
                                                ToolCallDelta(
                                                    index = event.index ?: 0,
                                                    id = block.id,
                                                    name = block.name,
                                                ),
                                        ),
                                    )
                                }
                            }
                            "content_block_delta" -> {
                                val text = event.delta?.text
                                val partialJson = event.delta?.partialJson
                                if (!text.isNullOrEmpty()) emit(StreamChunk(delta = text, done = false))
                                if (partialJson != null) {
                                    emit(
                                        StreamChunk(
                                            delta = "",
                                            done = false,
                                            toolCallDelta =
                                                ToolCallDelta(
                                                    index = event.index ?: 0,
                                                    argumentsDelta = partialJson,
                                                ),
                                        ),
                                    )
                                }
                            }
                            "message_stop" -> emit(StreamChunk(delta = "", done = true))
                        }
                    }
                }
        }
}

internal fun HttpRequestBuilder.anthropicHeaders(
    apiKey: String,
    allowBrowserAccess: Boolean = false,
) {
    header("x-api-key", apiKey)
    header("anthropic-version", ANTHROPIC_VERSION)
    if (allowBrowserAccess) {
        header(ANTHROPIC_BROWSER_ACCESS_HEADER, "true")
    }
    contentType(ContentType.Application.Json)
}
