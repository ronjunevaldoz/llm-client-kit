package io.github.ronjunevaldoz.llmclient.openai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class OpenAIChatRequestDto(
    val model: String,
    val messages: List<OpenAIMessageDto>,
    val temperature: Double? = null,
    @SerialName("max_tokens") val maxTokens: Int? = null,
    @SerialName("top_p") val topP: Double? = null,
    val stop: List<String>? = null,
    val stream: Boolean = false,
    val tools: List<OpenAIToolDto>? = null,
    @SerialName("tool_choice") val toolChoice: JsonElement? = null,
)

@Serializable
internal data class OpenAIMessageDto(
    val role: String,
    val content: JsonElement? = null,
    @SerialName("tool_calls") val toolCalls: List<OpenAIToolCallDto>? = null,
    @SerialName("tool_call_id") val toolCallId: String? = null,
)

@Serializable
internal data class OpenAIContentPartDto(
    val type: String,
    val text: String? = null,
    @SerialName("image_url") val imageUrl: OpenAIImageUrlDto? = null,
)

@Serializable
internal data class OpenAIImageUrlDto(
    val url: String,
)

@Serializable
internal data class OpenAIToolDto(
    val type: String = "function",
    val function: OpenAIFunctionDefDto,
)

@Serializable
internal data class OpenAIFunctionDefDto(
    val name: String,
    val description: String,
    val parameters: JsonObject,
)

@Serializable
internal data class OpenAIToolCallDto(
    val id: String? = null,
    val type: String = "function",
    val function: OpenAIFunctionCallDto,
    val index: Int? = null,
)

@Serializable
internal data class OpenAIFunctionCallDto(
    val name: String? = null,
    val arguments: String? = null,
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
    @SerialName("tool_calls") val toolCalls: List<OpenAIToolCallDto>? = null,
)

@Serializable
internal data class OpenAIUsageDto(
    @SerialName("prompt_tokens") val promptTokens: Int,
    @SerialName("completion_tokens") val completionTokens: Int,
    @SerialName("total_tokens") val totalTokens: Int,
)
