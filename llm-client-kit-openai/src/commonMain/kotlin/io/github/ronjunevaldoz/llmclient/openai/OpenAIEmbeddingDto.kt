package io.github.ronjunevaldoz.llmclient.openai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OpenAIEmbeddingRequestDto(
    val model: String,
    val input: List<String>,
)

@Serializable
internal data class OpenAIEmbeddingResponseDto(
    val model: String,
    val data: List<OpenAIEmbeddingDataDto>,
    val usage: OpenAIEmbeddingUsageDto? = null,
)

@Serializable
internal data class OpenAIEmbeddingDataDto(
    val embedding: List<Double>,
    val index: Int,
)

@Serializable
internal data class OpenAIEmbeddingUsageDto(
    @SerialName("prompt_tokens") val promptTokens: Int,
    @SerialName("total_tokens") val totalTokens: Int,
)
