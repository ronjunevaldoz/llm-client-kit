package io.github.ronjunevaldoz.llmclient.openai

import kotlinx.serialization.Serializable

@Serializable
internal data class OpenAIChatRequestDto(
    val model: String,
    val messages: List<OpenAIMessageDto>,
    val temperature: Double? = null,
    val max_tokens: Int? = null,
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
    val finish_reason: String? = null,
)

@Serializable
internal data class OpenAIDeltaDto(
    val content: String? = null,
)

@Serializable
internal data class OpenAIUsageDto(
    val prompt_tokens: Int,
    val completion_tokens: Int,
    val total_tokens: Int,
)
