package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatResponse
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolCall
import io.github.ronjunevaldoz.llmclient.Usage
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.CancellationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

internal fun String.toLlmRole(): LlmRole =
    when (this) {
        "system" -> LlmRole.SYSTEM
        "assistant" -> LlmRole.ASSISTANT
        "tool" -> LlmRole.TOOL
        else -> LlmRole.USER
    }

internal fun OpenAIChatResponseDto.toChatResponse(): ChatResponse {
    val ok = HttpStatusCode.OK.value
    val choice = choices.firstOrNull() ?: throw LlmError.ApiError(ok, "OpenAI response had no choices")
    val message = choice.message ?: throw LlmError.ApiError(ok, "OpenAI response had no message")
    return ChatResponse(
        id = id,
        model = model,
        message =
            LlmMessage(
                role = message.role.toLlmRole(),
                content = message.content.asPlainText(),
                toolCalls = message.toolCalls?.map { it.toToolCall() },
            ),
        usage = usage?.let { Usage(it.promptTokens, it.completionTokens, it.totalTokens) },
    )
}

internal fun JsonElement?.asPlainText(): String? {
    val primitive = this as? JsonPrimitive ?: return null
    return if (primitive.isString) primitive.content else null
}

internal fun OpenAIToolCallDto.toToolCall() =
    ToolCall(id = id.orEmpty(), name = function.name.orEmpty(), arguments = function.arguments.orEmpty())

internal fun Throwable.toLlmError(): LlmError =
    when (this) {
        is LlmError -> this
        is CancellationException -> throw this
        is ClientRequestException -> LlmError.ApiError(response.status.value, message)
        is ServerResponseException -> LlmError.ApiError(response.status.value, message)
        else -> LlmError.NetworkError(this)
    }
