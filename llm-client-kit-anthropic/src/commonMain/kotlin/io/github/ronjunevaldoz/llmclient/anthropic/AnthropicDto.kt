package io.github.ronjunevaldoz.llmclient.anthropic

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class AnthropicRequestDto(
    val model: String,
    val messages: List<AnthropicMessageDto>,
    @SerialName("max_tokens") val maxTokens: Int,
    val system: JsonElement? = null,
    val temperature: Double? = null,
    @SerialName("top_p") val topP: Double? = null,
    @SerialName("stop_sequences") val stopSequences: List<String>? = null,
    val stream: Boolean = false,
    val tools: List<AnthropicToolDto>? = null,
    @SerialName("tool_choice") val toolChoice: JsonElement? = null,
)

@Serializable
internal data class AnthropicMessageDto(
    val role: String,
    val content: JsonElement,
)

@Serializable
internal data class AnthropicToolDto(
    val name: String,
    val description: String,
    @SerialName("input_schema") val inputSchema: JsonObject,
)

@Serializable
internal data class AnthropicResponseDto(
    val id: String,
    val model: String,
    val role: String,
    val content: List<AnthropicContentBlockDto>,
    val usage: AnthropicUsageDto? = null,
)

@Serializable
internal data class AnthropicContentBlockDto(
    val type: String,
    val text: String? = null,
    val id: String? = null,
    val name: String? = null,
    val input: JsonElement? = null,
)

@Serializable
internal data class AnthropicUsageDto(
    @SerialName("input_tokens") val inputTokens: Int,
    @SerialName("output_tokens") val outputTokens: Int,
)

@Serializable
internal data class AnthropicStreamEventDto(
    val type: String,
    val index: Int? = null,
    @SerialName("content_block") val contentBlock: AnthropicContentBlockDto? = null,
    val delta: AnthropicStreamDeltaDto? = null,
)

@Serializable
internal data class AnthropicStreamDeltaDto(
    val type: String? = null,
    val text: String? = null,
    @SerialName("partial_json") val partialJson: String? = null,
)
