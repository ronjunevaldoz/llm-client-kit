package io.github.ronjunevaldoz.llmclient.anthropic

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class AnthropicCreateBatchRequestDto(
    val requests: List<AnthropicBatchRequestItemDto>,
)

@Serializable
internal data class AnthropicBatchRequestItemDto(
    @SerialName("custom_id") val customId: String,
    val params: JsonObject,
)

@Serializable
internal data class AnthropicBatchDto(
    val id: String,
    @SerialName("processing_status") val processingStatus: String,
    @SerialName("request_counts") val requestCounts: AnthropicBatchRequestCountsDto? = null,
    @SerialName("results_url") val resultsUrl: String? = null,
)

@Serializable
internal data class AnthropicBatchRequestCountsDto(
    val processing: Int,
    val succeeded: Int,
    val errored: Int,
    val canceled: Int,
    val expired: Int,
)

@Serializable
internal data class AnthropicBatchResultLineDto(
    @SerialName("custom_id") val customId: String,
    val result: AnthropicBatchResultDto,
)

@Serializable
internal data class AnthropicBatchResultDto(
    val type: String,
    val message: AnthropicResponseDto? = null,
    val error: JsonElement? = null,
)
