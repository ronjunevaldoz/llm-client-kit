package io.github.ronjunevaldoz.llmclient.anthropic

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ChatResponse
import io.github.ronjunevaldoz.llmclient.ContentPart
import io.github.ronjunevaldoz.llmclient.ImageSource
import io.github.ronjunevaldoz.llmclient.LlmClient
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.StreamChunk
import io.github.ronjunevaldoz.llmclient.ToolCall
import io.github.ronjunevaldoz.llmclient.ToolCallDelta
import io.github.ronjunevaldoz.llmclient.ToolChoice
import io.github.ronjunevaldoz.llmclient.ToolDefinition
import io.github.ronjunevaldoz.llmclient.Usage
import io.github.ronjunevaldoz.llmclient.network.createLlmHttpClient
import io.github.ronjunevaldoz.llmclient.network.sseDataPayloads
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val ANTHROPIC_VERSION = "2023-06-01"
private const val DEFAULT_MAX_TOKENS = 1024

/** [LlmClient] backed by Anthropic's official Messages REST API. */
public class AnthropicClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.anthropic.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : LlmClient {
    override suspend fun chat(request: ChatRequest): ChatResponse =
        runCatching {
            val response =
                httpClient.post("$baseUrl/messages") {
                    anthropicHeaders(apiKey)
                    setBody(request.toDto(stream = false))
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
                    anthropicHeaders(apiKey)
                    setBody(request.toDto(stream = true))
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

private fun HttpRequestBuilder.anthropicHeaders(apiKey: String) {
    header("x-api-key", apiKey)
    header("anthropic-version", ANTHROPIC_VERSION)
    contentType(ContentType.Application.Json)
}

private fun ChatRequest.toDto(stream: Boolean): AnthropicRequestDto {
    val systemPrompt = messages.firstOrNull { it.role == LlmRole.SYSTEM }?.content
    val conversation = messages.filter { it.role != LlmRole.SYSTEM }
    val sendTools = toolChoice != ToolChoice.None
    return AnthropicRequestDto(
        model = model,
        messages = conversation.map { AnthropicMessageDto(role = it.role.toDto(), content = it.toAnthropicContent()) },
        maxTokens = maxTokens ?: DEFAULT_MAX_TOKENS,
        system = systemPrompt,
        temperature = temperature,
        stream = stream,
        tools = if (sendTools) tools?.map { it.toDto() } else null,
        toolChoice = if (sendTools) toolChoice?.toDto() else null,
    )
}

private fun LlmRole.toDto(): String =
    when (this) {
        LlmRole.ASSISTANT -> "assistant"
        else -> "user"
    }

private fun LlmMessage.toAnthropicContent(): JsonElement =
    when {
        role == LlmRole.TOOL ->
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "tool_result")
                        put("tool_use_id", toolCallId.orEmpty())
                        put("content", content.orEmpty())
                    },
                )
            }
        !contentParts.isNullOrEmpty() -> {
            val parts = contentParts ?: emptyList()
            buildJsonArray {
                parts.forEach { part ->
                    add(
                        when (part) {
                            is ContentPart.Text ->
                                buildJsonObject {
                                    put("type", "text")
                                    put("text", part.text)
                                }
                            is ContentPart.Image ->
                                buildJsonObject {
                                    put("type", "image")
                                    put("source", part.source.toAnthropicSource())
                                }
                        },
                    )
                }
            }
        }
        !toolCalls.isNullOrEmpty() -> {
            val calls = toolCalls ?: emptyList()
            buildJsonArray {
                if (!content.isNullOrEmpty()) {
                    add(
                        buildJsonObject {
                            put("type", "text")
                            put("text", content)
                        },
                    )
                }
                calls.forEach { call ->
                    add(
                        buildJsonObject {
                            put("type", "tool_use")
                            put("id", call.id)
                            put("name", call.name)
                            put("input", Json.parseToJsonElement(call.arguments.ifBlank { "{}" }))
                        },
                    )
                }
            }
        }
        else -> JsonPrimitive(content.orEmpty())
    }

private fun ImageSource.toAnthropicSource(): JsonElement =
    when (this) {
        is ImageSource.Url ->
            buildJsonObject {
                put("type", "url")
                put("url", url)
            }
        is ImageSource.Base64 ->
            buildJsonObject {
                put("type", "base64")
                put("media_type", mediaType)
                put("data", data)
            }
    }

private fun ToolDefinition.toDto() = AnthropicToolDto(name = name, description = description, inputSchema = parameters)

private fun ToolChoice.toDto(): JsonElement =
    when (this) {
        ToolChoice.Auto -> buildJsonObject { put("type", "auto") }
        ToolChoice.Required -> buildJsonObject { put("type", "any") }
        is ToolChoice.Specific ->
            buildJsonObject {
                put("type", "tool")
                put("name", name)
            }
        ToolChoice.None -> buildJsonObject { put("type", "auto") }
    }

private fun AnthropicResponseDto.toChatResponse(): ChatResponse {
    val text = content.filter { it.type == "text" }.joinToString("") { it.text.orEmpty() }
    val toolCalls =
        content
            .filter { it.type == "tool_use" }
            .map { block ->
                ToolCall(
                    id = block.id.orEmpty(),
                    name = block.name.orEmpty(),
                    arguments = block.input?.toString().orEmpty(),
                )
            }
    return ChatResponse(
        id = id,
        model = model,
        message =
            LlmMessage(
                role = LlmRole.ASSISTANT,
                content = text.ifEmpty { null },
                toolCalls = toolCalls.ifEmpty { null },
            ),
        usage = usage?.let { Usage(it.inputTokens, it.outputTokens, it.inputTokens + it.outputTokens) },
    )
}

private fun Throwable.toLlmError(): LlmError =
    when (this) {
        is LlmError -> this
        is CancellationException -> throw this
        is ClientRequestException -> LlmError.ApiError(response.status.value, message)
        is ServerResponseException -> LlmError.ApiError(response.status.value, message)
        else -> LlmError.NetworkError(this)
    }
