package io.github.ronjunevaldoz.llmclient.openai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OpenAIFileDto(
    val id: String,
    val filename: String? = null,
    val bytes: Long? = null,
    val purpose: String? = null,
    @SerialName("created_at") val createdAt: Long? = null,
)

@Serializable
internal data class OpenAIFileListResponseDto(
    val data: List<OpenAIFileDto>,
)

@Serializable
internal data class OpenAIFileDeleteResponseDto(
    val id: String,
    val deleted: Boolean,
)
