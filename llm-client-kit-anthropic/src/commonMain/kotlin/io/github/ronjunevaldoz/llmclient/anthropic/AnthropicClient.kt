package io.github.ronjunevaldoz.llmclient.anthropic

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ChatResponse
import io.github.ronjunevaldoz.llmclient.LlmClient
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.StreamChunk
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
                            "content_block_delta" -> {
                                val text = event.delta?.text
                                if (!text.isNullOrEmpty()) emit(StreamChunk(delta = text, done = false))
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
    return AnthropicRequestDto(
        model = model,
        messages = conversation.map { AnthropicMessageDto(role = it.role.toDto(), content = it.content) },
        max_tokens = maxTokens ?: DEFAULT_MAX_TOKENS,
        system = systemPrompt,
        temperature = temperature,
        stream = stream,
    )
}

private fun LlmRole.toDto(): String =
    when (this) {
        LlmRole.ASSISTANT -> "assistant"
        else -> "user"
    }

private fun AnthropicResponseDto.toChatResponse(): ChatResponse {
    val text = content.firstOrNull { it.type == "text" }?.text.orEmpty()
    return ChatResponse(
        id = id,
        model = model,
        message = LlmMessage(role = LlmRole.ASSISTANT, content = text),
        usage = usage?.let { Usage(it.input_tokens, it.output_tokens, it.input_tokens + it.output_tokens) },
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
