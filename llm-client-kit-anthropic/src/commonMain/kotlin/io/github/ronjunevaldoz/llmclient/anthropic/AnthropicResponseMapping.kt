package io.github.ronjunevaldoz.llmclient.anthropic

import io.github.ronjunevaldoz.llmclient.ChatResponse
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolCall
import io.github.ronjunevaldoz.llmclient.Usage
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.utils.io.CancellationException

internal fun AnthropicResponseDto.toChatResponse(): ChatResponse {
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

internal fun Throwable.toLlmError(): LlmError =
    when (this) {
        is LlmError -> this
        is CancellationException -> throw this
        is ClientRequestException -> LlmError.ApiError(response.status.value, message)
        is ServerResponseException -> LlmError.ApiError(response.status.value, message)
        else -> LlmError.NetworkError(this)
    }
