package io.github.ronjunevaldoz.llmclient.openai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OpenAIModelListResponseDto(
    @SerialName("object") val objectType: String? = null,
    val data: List<OpenAIModelDto>,
)

@Serializable
internal data class OpenAIModelDto(
    val id: String,
    @SerialName("object") val objectType: String? = null,
    val created: Long? = null,
    @SerialName("owned_by") val ownedBy: String? = null,
)
