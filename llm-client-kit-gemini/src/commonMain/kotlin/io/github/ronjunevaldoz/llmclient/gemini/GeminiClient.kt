package io.github.ronjunevaldoz.llmclient.gemini

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ChatResponse
import io.github.ronjunevaldoz.llmclient.LlmClient
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.ModelInfo
import io.github.ronjunevaldoz.llmclient.ModelListingClient
import io.github.ronjunevaldoz.llmclient.StreamChunk
import io.github.ronjunevaldoz.llmclient.ToolCallDelta
import io.github.ronjunevaldoz.llmclient.network.createLlmHttpClient
import io.github.ronjunevaldoz.llmclient.network.sseDataPayloads
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

private val streamJson = Json { ignoreUnknownKeys = true }

/** [LlmClient] backed by Google Gemini's official GenerateContent REST API. */
public class GeminiClient(
    private val apiKey: String,
    private val baseUrl: String = "https://generativelanguage.googleapis.com",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : LlmClient,
    ModelListingClient {
    override suspend fun listModels(): List<ModelInfo> =
        runCatching {
            val response =
                httpClient.get("${baseUrl.trimEnd('/')}/v1beta/models") {
                    header("x-goog-api-key", apiKey)
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<GeminiModelListResponseDto>().models.map {
                ModelInfo(
                    id = it.name.removePrefix("models/"),
                    ownedBy = it.displayName ?: "google",
                )
            }
        }.getOrElse { throwable ->
            throw throwable.toLlmError()
        }

    override suspend fun chat(request: ChatRequest): ChatResponse =
        runCatching {
            val model = request.model.removePrefix("models/")
            val response =
                httpClient.post("${baseUrl.trimEnd('/')}/v1beta/models/$model:generateContent") {
                    header("x-goog-api-key", apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(request.toGeminiRequestJson())
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<GeminiResponseDto>().toChatResponse(request.model)
        }.getOrElse { throwable ->
            throw throwable.toLlmError()
        }

    override fun chatStream(request: ChatRequest): Flow<StreamChunk> =
        flow {
            val model = request.model.removePrefix("models/")
            var toolCallIndex = 0
            httpClient
                .preparePost("${baseUrl.trimEnd('/')}/v1beta/models/$model:streamGenerateContent?alt=sse") {
                    header("x-goog-api-key", apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(request.toGeminiRequestJson())
                }.execute { response ->
                    if (!response.status.isSuccess()) {
                        throw LlmError.ApiError(response.status.value, response.bodyAsText())
                    }
                    sseDataPayloads(response.bodyAsChannel()).collect { payload ->
                        val chunk = runCatching { streamJson.decodeFromString<GeminiResponseDto>(payload) }.getOrNull()
                        val parts =
                            chunk
                                ?.candidates
                                ?.firstOrNull()
                                ?.content
                                ?.parts
                                .orEmpty()
                        for (part in parts) {
                            val text = part.text
                            if (!text.isNullOrEmpty()) {
                                emit(StreamChunk(delta = text, done = false))
                            }
                            val call = part.functionCall
                            if (call != null) {
                                val index = toolCallIndex++
                                val id = call.id?.takeIf(String::isNotBlank) ?: "gemini_${index + 1}_${call.name}"
                                val argsJson = (call.args ?: JsonObject(emptyMap())).toString()
                                emit(
                                    StreamChunk(
                                        delta = "",
                                        done = false,
                                        toolCallDelta =
                                            ToolCallDelta(
                                                index = index,
                                                id = id,
                                                name = call.name,
                                                argumentsDelta = argsJson,
                                            ),
                                    ),
                                )
                            }
                        }
                    }
                    emit(StreamChunk(delta = "", done = true))
                }
        }
}
