package io.github.ronjunevaldoz.llmclient.anthropic

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class AnthropicCountTokensRequestDto(
    val model: String,
    val messages: List<AnthropicMessageDto>,
    val system: String? = null,
    val tools: List<AnthropicToolDto>? = null,
)

@Serializable
internal data class AnthropicCountTokensResponseDto(
    @SerialName("input_tokens") val inputTokens: Int,
)
