package io.github.ronjunevaldoz.llmclient.openai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
internal data class OpenAICreateBatchRequestDto(
    @SerialName("input_file_id") val inputFileId: String,
    val endpoint: String,
    @SerialName("completion_window") val completionWindow: String,
)

@Serializable
internal data class OpenAIBatchDto(
    val id: String,
    val status: String,
    @SerialName("request_counts") val requestCounts: OpenAIBatchRequestCountsDto? = null,
    @SerialName("output_file_id") val outputFileId: String? = null,
)

@Serializable
internal data class OpenAIBatchRequestCountsDto(
    val total: Int,
    val completed: Int,
    val failed: Int,
)

@Serializable
internal data class OpenAIBatchResultLineDto(
    @SerialName("custom_id") val customId: String,
    val response: OpenAIBatchResultResponseDto? = null,
    val error: JsonElement? = null,
)

@Serializable
internal data class OpenAIBatchResultResponseDto(
    @SerialName("status_code") val statusCode: Int,
    val body: OpenAIChatResponseDto,
)
