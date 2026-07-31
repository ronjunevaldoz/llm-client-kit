package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolChoice
import io.github.ronjunevaldoz.llmclient.ToolDefinition
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Builds a request body for OpenAI's Responses API (`/v1/responses`). Text and tool calling
 * only — vision content parts are not supported by this mapping.
 */
internal fun ChatRequest.toResponsesRequestJson(stream: Boolean): JsonObject {
    val base =
        buildJsonObject {
            put("model", model)
            put(
                "input",
                buildJsonArray {
                    messages.forEach { message ->
                        message.toResponsesInputItems().forEach { add(it) }
                    }
                },
            )
            temperature?.let { put("temperature", it) }
            topP?.let { put("top_p", it) }
            put("stream", stream)
            tools?.let { put("tools", buildJsonArray { it.forEach { tool -> add(tool.toResponsesDto()) } }) }
            toolChoice?.let { put("tool_choice", it.toResponsesDto()) }
        }
    val extra = providerOptions ?: return base
    return JsonObject(base + extra)
}

private fun LlmMessage.toResponsesInputItems(): List<JsonElement> {
    val calls = toolCalls
    return when {
        role == LlmRole.TOOL ->
            listOf(
                buildJsonObject {
                    put("type", "function_call_output")
                    put("call_id", toolCallId.orEmpty())
                    put("output", content.orEmpty())
                },
            )
        !calls.isNullOrEmpty() ->
            calls.map { call ->
                buildJsonObject {
                    put("type", "function_call")
                    put("call_id", call.id)
                    put("name", call.name)
                    put("arguments", call.arguments)
                }
            }
        else ->
            listOf(
                buildJsonObject {
                    put("role", role.toResponsesRole())
                    put("content", content.orEmpty())
                },
            )
    }
}

private fun LlmRole.toResponsesRole(): String =
    when (this) {
        LlmRole.SYSTEM -> "system"
        LlmRole.USER -> "user"
        LlmRole.ASSISTANT -> "assistant"
        LlmRole.TOOL -> "user"
    }

private fun ToolDefinition.toResponsesDto(): JsonElement =
    buildJsonObject {
        put("type", "function")
        put("name", name)
        put("description", description)
        put("parameters", parameters)
    }

private fun ToolChoice.toResponsesDto(): JsonElement =
    when (this) {
        ToolChoice.Auto -> JsonPrimitive("auto")
        ToolChoice.None -> JsonPrimitive("none")
        ToolChoice.Required -> JsonPrimitive("required")
        is ToolChoice.Specific ->
            buildJsonObject {
                put("type", "function")
                put("name", name)
            }
    }
