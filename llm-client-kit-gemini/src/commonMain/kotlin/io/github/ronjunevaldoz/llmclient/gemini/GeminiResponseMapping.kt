package io.github.ronjunevaldoz.llmclient.gemini

import io.github.ronjunevaldoz.llmclient.ChatResponse
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolCall
import io.github.ronjunevaldoz.llmclient.Usage
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.utils.io.CancellationException

internal fun GeminiResponseDto.toChatResponse(requestedModel: String): ChatResponse {
    val parts =
        candidates
            .firstOrNull()
            ?.content
            ?.parts
            .orEmpty()
    val text = parts.mapNotNull { it.text }.joinToString("")
    val toolCalls =
        parts
            .mapIndexedNotNull { index, part ->
                val call = part.functionCall ?: return@mapIndexedNotNull null
                ToolCall(
                    id = call.id?.takeIf(String::isNotBlank) ?: "gemini_${index + 1}_${call.name}",
                    name = call.name,
                    arguments = (call.args ?: kotlinx.serialization.json.JsonObject(emptyMap())).toString(),
                )
            }
    return ChatResponse(
        id = responseId.orEmpty(),
        model = modelVersion ?: requestedModel,
        message =
            LlmMessage(
                role = LlmRole.ASSISTANT,
                content = text.ifEmpty { null },
                toolCalls = toolCalls.ifEmpty { null },
            ),
        usage =
            usageMetadata?.let { meta ->
                Usage(
                    promptTokens = meta.promptTokenCount,
                    completionTokens = meta.candidatesTokenCount,
                    totalTokens = meta.totalTokenCount,
                )
            },
    )
}

internal fun Throwable.toLlmError(): LlmError =
    when (this) {
        is LlmError -> this
        is CancellationException -> throw this
        is ClientRequestException -> LlmError.ApiError(response.status.value, message)
        is ServerResponseException -> LlmError.ApiError(response.status.value, message)
        else -> LlmError.NetworkError(this)
    }
