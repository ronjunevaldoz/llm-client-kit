package io.github.ronjunevaldoz.llmclient.openai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OpenAITranscriptionResponseDto(
    val text: String,
)

@Serializable
internal data class OpenAISpeechRequestDto(
    val model: String,
    val input: String,
    val voice: String,
    @SerialName("response_format") val responseFormat: String? = null,
)
