package io.github.ronjunevaldoz.llmclient.gemini

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ContentPart
import io.github.ronjunevaldoz.llmclient.ImageSource
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolChoice
import io.github.ronjunevaldoz.llmclient.ToolDefinition
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal fun ChatRequest.toGeminiRequestJson(): JsonObject {
    val systemPrompt =
        messages
            .filter { it.role == LlmRole.SYSTEM }
            .mapNotNull { it.content?.takeIf(String::isNotBlank) }
            .joinToString("\n\n")
    val conversation = messages.filter { it.role != LlmRole.SYSTEM }
    val toolNamesById = resolveToolNames(conversation)
    val base =
        buildJsonObject {
            if (systemPrompt.isNotBlank()) {
                putJsonObject("systemInstruction") {
                    putJsonArray("parts") {
                        add(buildJsonObject { put("text", systemPrompt) })
                    }
                }
            }
            put("contents", conversation.toGeminiContents(toolNamesById))
            buildGenerationConfig()?.let { put("generationConfig", it) }
            val sendTools = toolChoice != ToolChoice.None
            if (sendTools && !tools.isNullOrEmpty()) {
                put("tools", tools!!.toGeminiTools())
            }
            toolChoice?.let { put("toolConfig", it.toGeminiToolConfig()) }
        }
    val extra = providerOptions ?: return base
    return JsonObject(base + extra)
}

private fun resolveToolNames(messages: List<LlmMessage>): Map<String, String> =
    buildMap {
        messages.forEach { message ->
            message.toolCalls.orEmpty().forEach { call ->
                if (call.id.isNotBlank() && call.name.isNotBlank()) {
                    put(call.id, call.name)
                }
            }
        }
    }

private fun List<LlmMessage>.toGeminiContents(toolNamesById: Map<String, String>): JsonArray =
    buildJsonArray {
        var index = 0
        while (index < this@toGeminiContents.size) {
            val current = this@toGeminiContents[index]
            if (current.role == LlmRole.TOOL) {
                val batch = mutableListOf<LlmMessage>()
                while (index < this@toGeminiContents.size && this@toGeminiContents[index].role == LlmRole.TOOL) {
                    batch += this@toGeminiContents[index]
                    index++
                }
                add(buildToolResponseContent(batch, toolNamesById))
            } else {
                add(current.toGeminiContent())
                index++
            }
        }
    }

private fun buildToolResponseContent(
    batch: List<LlmMessage>,
    toolNamesById: Map<String, String>,
): JsonObject =
    buildJsonObject {
        put("role", "user")
        putJsonArray("parts") {
            for (result in batch) {
                val callId = result.toolCallId.orEmpty()
                val functionName = toolNamesById[callId] ?: callId.ifBlank { "tool" }
                add(
                    buildJsonObject {
                        putJsonObject("functionResponse") {
                            put("name", functionName)
                            putJsonObject("response") {
                                put("output", result.content.orEmpty())
                            }
                        }
                    },
                )
                result.contentParts.orEmpty().forEach { part ->
                    part.toGeminiPartOrNull()?.let(::add)
                }
            }
        }
    }

private fun LlmMessage.toGeminiContent(): JsonObject =
    buildJsonObject {
        put("role", if (role == LlmRole.ASSISTANT) "model" else "user")
        putJsonArray("parts") {
            val parts = contentParts
            if (!parts.isNullOrEmpty()) {
                parts.forEach { part -> part.toGeminiPartOrNull()?.let(::add) }
            } else if (!content.isNullOrEmpty()) {
                add(buildJsonObject { put("text", content) })
            }
            toolCalls.orEmpty().forEach { call ->
                val argsElement =
                    runCatching { Json.parseToJsonElement(call.arguments.ifBlank { "{}" }) as? JsonObject }
                        .getOrNull() ?: JsonObject(emptyMap())
                add(
                    buildJsonObject {
                        putJsonObject("functionCall") {
                            put("name", call.name)
                            put("args", argsElement)
                        }
                    },
                )
            }
        }
    }

private fun ContentPart.toGeminiPartOrNull(): JsonObject? =
    when (this) {
        is ContentPart.Text -> buildJsonObject { put("text", text) }
        is ContentPart.Image ->
            when (val src = source) {
                is ImageSource.Base64 ->
                    buildJsonObject {
                        putJsonObject("inlineData") {
                            put("mimeType", src.mediaType)
                            put("data", src.data)
                        }
                    }
                is ImageSource.Url ->
                    buildJsonObject {
                        putJsonObject("fileData") {
                            put("fileUri", src.url)
                        }
                    }
            }
    }

private fun ChatRequest.buildGenerationConfig(): JsonObject? {
    val hasConfig = temperature != null || maxTokens != null || topP != null || !stopSequences.isNullOrEmpty()
    if (!hasConfig) return null
    return buildJsonObject {
        temperature?.let { put("temperature", it) }
        maxTokens?.let { put("maxOutputTokens", it) }
        topP?.let { put("topP", it) }
        stopSequences?.takeIf { it.isNotEmpty() }?.let { stops ->
            putJsonArray("stopSequences") {
                stops.forEach { add(JsonPrimitive(it)) }
            }
        }
    }
}

private fun List<ToolDefinition>.toGeminiTools(): JsonArray =
    buildJsonArray {
        add(
            buildJsonObject {
                putJsonArray("functionDeclarations") {
                    forEach { tool ->
                        add(
                            buildJsonObject {
                                put("name", tool.name)
                                put("description", tool.description)
                                put("parameters", sanitizeGeminiSchema(tool.parameters))
                            },
                        )
                    }
                }
            },
        )
    }

private fun ToolChoice.toGeminiToolConfig(): JsonObject =
    buildJsonObject {
        putJsonObject("functionCallingConfig") {
            when (this@toGeminiToolConfig) {
                ToolChoice.Auto -> put("mode", "AUTO")
                ToolChoice.None -> put("mode", "NONE")
                ToolChoice.Required -> put("mode", "ANY")
                is ToolChoice.Specific -> {
                    put("mode", "ANY")
                    putJsonArray("allowedFunctionNames") { add(JsonPrimitive(name)) }
                }
            }
        }
    }
