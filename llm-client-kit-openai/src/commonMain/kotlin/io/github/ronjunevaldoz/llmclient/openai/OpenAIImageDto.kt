package io.github.ronjunevaldoz.llmclient.openai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OpenAIImageRequestDto(
    val prompt: String,
    val model: String? = null,
    val n: Int? = null,
    val size: String? = null,
)

@Serializable
internal data class OpenAIImageResponseDto(
    val data: List<OpenAIImageDataDto>,
)

@Serializable
internal data class OpenAIImageDataDto(
    val url: String? = null,
    @SerialName("b64_json") val base64Json: String? = null,
)
