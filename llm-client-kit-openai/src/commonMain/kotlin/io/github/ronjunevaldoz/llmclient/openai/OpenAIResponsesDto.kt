package io.github.ronjunevaldoz.llmclient.openai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OpenAIResponsesResponseDto(
    val id: String,
    val model: String,
    val output: List<OpenAIResponsesOutputItemDto> = emptyList(),
    val usage: OpenAIResponsesUsageDto? = null,
)

@Serializable
internal data class OpenAIResponsesOutputItemDto(
    val type: String,
    val content: List<OpenAIResponsesContentPartDto>? = null,
    @SerialName("call_id") val callId: String? = null,
    val name: String? = null,
    val arguments: String? = null,
)

@Serializable
internal data class OpenAIResponsesContentPartDto(
    val type: String,
    val text: String? = null,
)

@Serializable
internal data class OpenAIResponsesUsageDto(
    @SerialName("input_tokens") val inputTokens: Int,
    @SerialName("output_tokens") val outputTokens: Int,
    @SerialName("total_tokens") val totalTokens: Int,
)

@Serializable
internal data class OpenAIResponsesStreamEventDto(
    val type: String,
    val delta: String? = null,
    val item: OpenAIResponsesOutputItemDto? = null,
    @SerialName("output_index") val outputIndex: Int? = null,
)
