package io.github.ronjunevaldoz.llmclient.anthropic

import kotlinx.serialization.Serializable

@Serializable
internal data class AnthropicRequestDto(
    val model: String,
    val messages: List<AnthropicMessageDto>,
    val max_tokens: Int,
    val system: String? = null,
    val temperature: Double? = null,
    val stream: Boolean = false,
)

@Serializable
internal data class AnthropicMessageDto(
    val role: String,
    val content: String,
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
)

@Serializable
internal data class AnthropicUsageDto(
    val input_tokens: Int,
    val output_tokens: Int,
)

@Serializable
internal data class AnthropicStreamEventDto(
    val type: String,
    val delta: AnthropicStreamDeltaDto? = null,
)

@Serializable
internal data class AnthropicStreamDeltaDto(
    val type: String? = null,
    val text: String? = null,
)
