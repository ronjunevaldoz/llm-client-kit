package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatResponse
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.StreamChunk
import io.github.ronjunevaldoz.llmclient.ToolCall
import io.github.ronjunevaldoz.llmclient.ToolCallDelta
import io.github.ronjunevaldoz.llmclient.Usage

internal fun OpenAIResponsesResponseDto.toChatResponse(): ChatResponse {
    val text =
        output
            .filter { it.type == "message" }
            .flatMap { it.content.orEmpty() }
            .filter { it.type == "output_text" }
            .joinToString("") { it.text.orEmpty() }
    val toolCalls =
        output
            .filter { it.type == "function_call" }
            .map { ToolCall(id = it.callId.orEmpty(), name = it.name.orEmpty(), arguments = it.arguments.orEmpty()) }
    return ChatResponse(
        id = id,
        model = model,
        message =
            LlmMessage(
                role = LlmRole.ASSISTANT,
                content = text.ifEmpty { null },
                toolCalls = toolCalls.ifEmpty { null },
            ),
        usage = usage?.let { Usage(it.inputTokens, it.outputTokens, it.totalTokens) },
    )
}

internal fun OpenAIResponsesStreamEventDto.toStreamChunks(): List<StreamChunk> =
    when (type) {
        "response.output_text.delta" ->
            delta?.takeIf { it.isNotEmpty() }?.let {
                listOf(
                    StreamChunk(delta = it, done = false),
                )
            }
        "response.output_item.added" ->
            item
                ?.takeIf { it.type == "function_call" }
                ?.let {
                    listOf(
                        StreamChunk(
                            delta = "",
                            done = false,
                            toolCallDelta = ToolCallDelta(index = outputIndex ?: 0, id = it.callId, name = it.name),
                        ),
                    )
                }
        "response.function_call_arguments.delta" ->
            delta?.let {
                listOf(
                    StreamChunk(
                        delta = "",
                        done = false,
                        toolCallDelta = ToolCallDelta(index = outputIndex ?: 0, argumentsDelta = it),
                    ),
                )
            }
        "response.completed" -> listOf(StreamChunk(delta = "", done = true))
        else -> null
    }.orEmpty()
