package io.github.ronjunevaldoz.llmclient.gemini

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class GeminiResponseDto(
    val responseId: String? = null,
    val modelVersion: String? = null,
    val candidates: List<GeminiCandidateDto> = emptyList(),
    val usageMetadata: GeminiUsageMetadataDto? = null,
)

@Serializable
internal data class GeminiCandidateDto(
    val content: GeminiContentDto? = null,
)

@Serializable
internal data class GeminiContentDto(
    val role: String? = null,
    val parts: List<GeminiPartDto> = emptyList(),
)

@Serializable
internal data class GeminiPartDto(
    val text: String? = null,
    val functionCall: GeminiFunctionCallDto? = null,
)

@Serializable
internal data class GeminiFunctionCallDto(
    val id: String? = null,
    val name: String,
    val args: JsonObject? = null,
)

@Serializable
internal data class GeminiUsageMetadataDto(
    val promptTokenCount: Int = 0,
    val candidatesTokenCount: Int = 0,
    val totalTokenCount: Int = 0,
)

@Serializable
internal data class GeminiModelListResponseDto(
    val models: List<GeminiModelDto> = emptyList(),
)

@Serializable
internal data class GeminiModelDto(
    val name: String,
    @SerialName("displayName") val displayName: String? = null,
)

internal fun sanitizeGeminiSchema(element: JsonElement): JsonElement =
    when (element) {
        is JsonObject ->
            kotlinx.serialization.json.buildJsonObject {
                for ((key, value) in element) {
                    if (key == "additionalProperties" || key == "\$schema") continue
                    put(key, sanitizeGeminiSchema(value))
                }
            }
        is kotlinx.serialization.json.JsonArray ->
            kotlinx.serialization.json.buildJsonArray {
                element.forEach { add(sanitizeGeminiSchema(it)) }
            }
        else -> element
    }
