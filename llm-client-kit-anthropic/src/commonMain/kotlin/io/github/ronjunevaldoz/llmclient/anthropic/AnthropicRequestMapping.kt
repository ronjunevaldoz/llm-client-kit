package io.github.ronjunevaldoz.llmclient.anthropic

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ContentPart
import io.github.ronjunevaldoz.llmclient.ImageSource
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolChoice
import io.github.ronjunevaldoz.llmclient.ToolDefinition
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

internal fun ChatRequest.toDto(stream: Boolean): AnthropicRequestDto {
    val systemMessage = messages.firstOrNull { it.role == LlmRole.SYSTEM }
    val conversation = messages.filter { it.role != LlmRole.SYSTEM }
    val sendTools = toolChoice != ToolChoice.None
    return AnthropicRequestDto(
        model = model,
        messages = conversation.toAnthropicMessages(),
        maxTokens = maxTokens ?: DEFAULT_MAX_TOKENS,
        system = systemMessage?.toSystemElement(),
        temperature = temperature,
        topP = topP,
        stopSequences = stopSequences,
        stream = stream,
        tools = if (sendTools) tools?.map { it.toDto() } else null,
        toolChoice = if (sendTools) toolChoice?.toDto() else null,
    )
}

private fun List<LlmMessage>.toAnthropicMessages(): List<AnthropicMessageDto> =
    buildList {
        var index = 0
        while (index < this@toAnthropicMessages.size) {
            val current = this@toAnthropicMessages[index]
            if (current.role == LlmRole.TOOL) {
                val toolBatch = mutableListOf<LlmMessage>()
                while (index < this@toAnthropicMessages.size && this@toAnthropicMessages[index].role == LlmRole.TOOL) {
                    toolBatch += this@toAnthropicMessages[index]
                    index++
                }
                val combined: JsonElement =
                    buildJsonArray {
                        toolBatch.forEach { add(it.toToolResultBlock()) }
                    }
                val hasCache = toolBatch.any { it.cacheBreakpoint }
                add(
                    AnthropicMessageDto(
                        role = "user",
                        content = if (hasCache) combined.withCacheControl() else combined,
                    ),
                )
            } else {
                val content = current.toAnthropicContent()
                add(
                    AnthropicMessageDto(
                        role = current.role.toDto(),
                        content = if (current.cacheBreakpoint) content.withCacheControl() else content,
                    ),
                )
                index++
            }
        }
    }

private fun LlmMessage.toToolResultBlock(): JsonObject =
    buildJsonObject {
        put("type", "tool_result")
        put("tool_use_id", toolCallId.orEmpty())
        val parts = contentParts
        if (!parts.isNullOrEmpty()) {
            put("content", parts.toAnthropicParts())
        } else {
            put("content", content.orEmpty())
        }
    }

private fun List<ContentPart>.toAnthropicParts(): JsonArray =
    buildJsonArray {
        forEach { part ->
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

private val ephemeralCacheControl = buildJsonObject { put("type", "ephemeral") }

private fun LlmMessage.toSystemElement(): JsonElement? =
    content?.let { text ->
        if (!cacheBreakpoint) {
            JsonPrimitive(text)
        } else {
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "text")
                        put("text", text)
                        put("cache_control", ephemeralCacheControl)
                    },
                )
            }
        }
    }

/** Marks the last content block as a prompt-caching boundary — everything up to it gets cached. */
private fun JsonElement.withCacheControl(): JsonElement =
    when (this) {
        is JsonPrimitive ->
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "text")
                        put("text", content)
                        put("cache_control", ephemeralCacheControl)
                    },
                )
            }
        is JsonArray -> {
            val lastBlock = lastOrNull()
            if (lastBlock !is JsonObject) {
                this
            } else {
                val updated = JsonObject(lastBlock + ("cache_control" to ephemeralCacheControl))
                JsonArray(dropLast(1) + updated)
            }
        }
        else -> this
    }

internal fun ChatRequest.toCountTokensDto(): AnthropicCountTokensRequestDto {
    val systemPrompt = messages.firstOrNull { it.role == LlmRole.SYSTEM }?.content
    val conversation = messages.filter { it.role != LlmRole.SYSTEM }
    return AnthropicCountTokensRequestDto(
        model = model,
        messages = conversation.toAnthropicMessages(),
        system = systemPrompt,
        tools = tools?.map { it.toDto() },
    )
}

private val requestJson = Json { encodeDefaults = false }

internal fun ChatRequest.toRequestJson(stream: Boolean): JsonObject {
    val base = requestJson.encodeToJsonElement(toDto(stream)).jsonObject
    val extra = providerOptions ?: return base
    return JsonObject(base + extra)
}

internal fun LlmRole.toDto(): String =
    when (this) {
        LlmRole.ASSISTANT -> "assistant"
        else -> "user"
    }

internal fun LlmMessage.toAnthropicContent(): JsonElement =
    when {
        role == LlmRole.TOOL -> buildJsonArray { add(toToolResultBlock()) }
        !contentParts.isNullOrEmpty() -> (contentParts ?: emptyList()).toAnthropicParts()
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

internal fun ImageSource.toAnthropicSource(): JsonElement =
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

internal fun ToolDefinition.toDto() = AnthropicToolDto(name = name, description = description, inputSchema = parameters)

internal fun ToolChoice.toDto(): JsonElement =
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
