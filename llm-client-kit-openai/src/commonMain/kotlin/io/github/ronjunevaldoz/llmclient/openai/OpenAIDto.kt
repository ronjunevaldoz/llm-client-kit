package io.github.ronjunevaldoz.llmclient.openai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OpenAIChatRequestDto(
    val model: String,
    val messages: List<OpenAIMessageDto>,
    val temperature: Double? = null,
    @SerialName("max_tokens") val maxTokens: Int? = null,
    val stream: Boolean = false,
)

@Serializable
internal data class OpenAIMessageDto(
    val role: String,
    val content: String,
)

@Serializable
internal data class OpenAIChatResponseDto(
    val id: String,
    val model: String,
    val choices: List<OpenAIChoiceDto>,
    val usage: OpenAIUsageDto? = null,
)

@Serializable
internal data class OpenAIChoiceDto(
    val index: Int,
    val message: OpenAIMessageDto? = null,
    val delta: OpenAIDeltaDto? = null,
    @SerialName("finish_reason") val finishReason: String? = null,
)

@Serializable
internal data class OpenAIDeltaDto(
    val content: String? = null,
)

@Serializable
internal data class OpenAIUsageDto(
    @SerialName("prompt_tokens") val promptTokens: Int,
    @SerialName("completion_tokens") val completionTokens: Int,
    @SerialName("total_tokens") val totalTokens: Int,
)
