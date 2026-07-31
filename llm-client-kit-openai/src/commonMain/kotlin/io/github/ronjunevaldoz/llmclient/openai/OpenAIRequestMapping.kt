package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ContentPart
import io.github.ronjunevaldoz.llmclient.ImageSource
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolCall
import io.github.ronjunevaldoz.llmclient.ToolChoice
import io.github.ronjunevaldoz.llmclient.ToolDefinition
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

internal fun ChatRequest.toDto(stream: Boolean) =
    OpenAIChatRequestDto(
        model = model,
        messages = messages.map { it.toDto() },
        temperature = temperature,
        maxTokens = maxTokens,
        topP = topP,
        stop = stopSequences,
        stream = stream,
        tools = tools?.map { it.toDto() },
        toolChoice = toolChoice?.toDto(),
    )

private val requestJson = Json { encodeDefaults = false }

internal fun ChatRequest.toRequestJson(stream: Boolean): JsonObject {
    val base = requestJson.encodeToJsonElement(toDto(stream)).jsonObject
    val extra = providerOptions ?: return base
    return JsonObject(base + extra)
}

internal fun LlmMessage.toDto() =
    OpenAIMessageDto(
        role = role.toDto(),
        content = toOpenAIContent(),
        toolCalls = toolCalls?.map { it.toDto() },
        toolCallId = toolCallId,
    )

internal fun LlmMessage.toOpenAIContent(): JsonElement? {
    val parts = contentParts
    return when {
        !parts.isNullOrEmpty() ->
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
                                    put("type", "image_url")
                                    putJsonObject("image_url") { put("url", part.source.toUrlString()) }
                                }
                        },
                    )
                }
            }
        content != null -> JsonPrimitive(content)
        else -> null
    }
}

internal fun ImageSource.toUrlString(): String =
    when (this) {
        is ImageSource.Url -> url
        is ImageSource.Base64 -> "data:$mediaType;base64,$data"
    }

internal fun ToolDefinition.toDto() =
    OpenAIToolDto(function = OpenAIFunctionDefDto(name = name, description = description, parameters = parameters))

internal fun ToolCall.toDto() =
    OpenAIToolCallDto(id = id, function = OpenAIFunctionCallDto(name = name, arguments = arguments))

internal fun ToolChoice.toDto() =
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

internal fun LlmRole.toDto(): String =
    when (this) {
        LlmRole.SYSTEM -> "system"
        LlmRole.USER -> "user"
        LlmRole.ASSISTANT -> "assistant"
        LlmRole.TOOL -> "tool"
    }
