package io.github.ronjunevaldoz.llmclient.anthropic

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class AnthropicModelListResponseDto(
    val data: List<AnthropicModelDto>,
)

@Serializable
internal data class AnthropicModelDto(
    val id: String,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)
