package io.github.ronjunevaldoz.llmclient.anthropic

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class AnthropicFileDto(
    val id: String,
    val filename: String? = null,
    @SerialName("size_bytes") val sizeBytes: Long? = null,
    @SerialName("mime_type") val mimeType: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
internal data class AnthropicFileListResponseDto(
    val data: List<AnthropicFileDto>,
)

@Serializable
internal data class AnthropicFileDeleteResponseDto(
    val id: String,
)
