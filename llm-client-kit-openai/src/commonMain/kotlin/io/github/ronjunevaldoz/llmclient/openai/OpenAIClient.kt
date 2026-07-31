package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ChatResponse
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
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** [LlmClient] backed by OpenAI's official chat completions REST API. */
public class OpenAIClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.openai.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : LlmClient {
    override suspend fun chat(request: ChatRequest): ChatResponse =
        runCatching {
            val response =
                httpClient.post("$baseUrl/chat/completions") {
                    bearerAuth(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(request.toDto(stream = false))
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
                    setBody(request.toDto(stream = true))
                }.execute { response ->
                    if (!response.status.isSuccess()) {
                        throw LlmError.ApiError(response.status.value, response.bodyAsText())
                    }
                    sseDataPayloads(response.bodyAsChannel()).collect { payload ->
                        if (payload == "[DONE]") {
                            emit(StreamChunk(delta = "", done = true))
                        } else {
                            val chunk = Json.decodeFromString<OpenAIChatResponseDto>(payload)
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

private fun ChatRequest.toDto(stream: Boolean) =
    OpenAIChatRequestDto(
        model = model,
        messages = messages.map { it.toDto() },
        temperature = temperature,
        maxTokens = maxTokens,
        stream = stream,
        tools = tools?.map { it.toDto() },
        toolChoice = toolChoice?.toDto(),
    )

private fun LlmMessage.toDto() =
    OpenAIMessageDto(
        role = role.toDto(),
        content = content,
        toolCalls = toolCalls?.map { it.toDto() },
        toolCallId = toolCallId,
    )

private fun ToolDefinition.toDto() =
    OpenAIToolDto(function = OpenAIFunctionDefDto(name = name, description = description, parameters = parameters))

private fun ToolCall.toDto() =
    OpenAIToolCallDto(id = id, function = OpenAIFunctionCallDto(name = name, arguments = arguments))

private fun ToolChoice.toDto() =
    when (this) {
        ToolChoice.Auto -> JsonPrimitive("auto")
        ToolChoice.None -> JsonPrimitive("none")
        ToolChoice.Required -> JsonPrimitive("required")
        is ToolChoice.Specific ->
            buildJsonObject {
                put("type", "function")
                putJsonObject("function") { put("name", name) }
            }
    }

private fun LlmRole.toDto(): String =
    when (this) {
        LlmRole.SYSTEM -> "system"
        LlmRole.USER -> "user"
        LlmRole.ASSISTANT -> "assistant"
        LlmRole.TOOL -> "tool"
    }

private fun String.toLlmRole(): LlmRole =
    when (this) {
        "system" -> LlmRole.SYSTEM
        "assistant" -> LlmRole.ASSISTANT
        "tool" -> LlmRole.TOOL
        else -> LlmRole.USER
    }

private fun OpenAIChatResponseDto.toChatResponse(): ChatResponse {
    val ok = HttpStatusCode.OK.value
    val choice = choices.firstOrNull() ?: throw LlmError.ApiError(ok, "OpenAI response had no choices")
    val message = choice.message ?: throw LlmError.ApiError(ok, "OpenAI response had no message")
    return ChatResponse(
        id = id,
        model = model,
        message =
            LlmMessage(
                role = message.role.toLlmRole(),
                content = message.content,
                toolCalls = message.toolCalls?.map { it.toToolCall() },
            ),
        usage = usage?.let { Usage(it.promptTokens, it.completionTokens, it.totalTokens) },
    )
}

private fun OpenAIToolCallDto.toToolCall() =
    ToolCall(id = id.orEmpty(), name = function.name.orEmpty(), arguments = function.arguments.orEmpty())

private fun Throwable.toLlmError(): LlmError =
    when (this) {
        is LlmError -> this
        is CancellationException -> throw this
        is ClientRequestException -> LlmError.ApiError(response.status.value, message)
        is ServerResponseException -> LlmError.ApiError(response.status.value, message)
        else -> LlmError.NetworkError(this)
    }
