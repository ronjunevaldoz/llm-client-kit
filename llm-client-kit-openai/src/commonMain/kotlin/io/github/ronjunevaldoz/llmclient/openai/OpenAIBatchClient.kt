package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.BatchClient
import io.github.ronjunevaldoz.llmclient.BatchInfo
import io.github.ronjunevaldoz.llmclient.BatchRequestCounts
import io.github.ronjunevaldoz.llmclient.BatchRequestItem
import io.github.ronjunevaldoz.llmclient.BatchResultItem
import io.github.ronjunevaldoz.llmclient.FileUploadRequest
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.network.createLlmHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val CHAT_ENDPOINT = "/v1/chat/completions"
private const val DEFAULT_COMPLETION_WINDOW = "24h"
private val batchResultJson = Json { ignoreUnknownKeys = true }

/** [BatchClient] backed by OpenAI's official batch REST API — chat completions only. */
public class OpenAIBatchClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.openai.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : BatchClient {
    private val filesClient = OpenAIFilesClient(apiKey, baseUrl, httpClient)

    override suspend fun createBatch(requests: List<BatchRequestItem>): BatchInfo =
        runCatching {
            val jsonl =
                requests.joinToString("\n") { item ->
                    Json.encodeToString(
                        buildJsonObject {
                            put("custom_id", item.customId)
                            put("method", "POST")
                            put("url", CHAT_ENDPOINT)
                            put("body", item.request.toRequestJson(stream = false))
                        },
                    )
                }
            val file =
                filesClient.uploadFile(
                    FileUploadRequest(
                        filename = "batch.jsonl",
                        content = jsonl.encodeToByteArray(),
                        mimeType = "application/jsonl",
                        purpose = "batch",
                    ),
                )
            val response =
                httpClient.post("$baseUrl/batches") {
                    bearerAuth(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(
                        OpenAICreateBatchRequestDto(
                            inputFileId = file.id,
                            endpoint = CHAT_ENDPOINT,
                            completionWindow = DEFAULT_COMPLETION_WINDOW,
                        ),
                    )
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIBatchDto>().toBatchInfo()
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun retrieveBatch(batchId: String): BatchInfo = fetchBatch(batchId).toBatchInfo()

    override suspend fun cancelBatch(batchId: String): BatchInfo =
        runCatching {
            val response =
                httpClient.post("$baseUrl/batches/$batchId/cancel") {
                    bearerAuth(apiKey)
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIBatchDto>().toBatchInfo()
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun listBatchResults(batchId: String): List<BatchResultItem> {
        val outputFileId = fetchBatch(batchId).outputFileId ?: return emptyList()
        val content = filesClient.downloadFileContent(outputFileId).decodeToString()
        return content
            .lineSequence()
            .filter { it.isNotBlank() }
            .map { batchResultJson.decodeFromString<OpenAIBatchResultLineDto>(it).toBatchResultItem() }
            .toList()
    }

    private suspend fun fetchBatch(batchId: String): OpenAIBatchDto =
        runCatching {
            val response = httpClient.get("$baseUrl/batches/$batchId") { bearerAuth(apiKey) }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIBatchDto>()
        }.getOrElse { throwable -> throw throwable.toLlmError() }
}

private fun OpenAIBatchDto.toBatchInfo() =
    BatchInfo(
        id = id,
        status = status,
        requestCounts = requestCounts?.let { BatchRequestCounts(it.total, it.completed, it.failed) },
    )

private fun OpenAIBatchResultLineDto.toBatchResultItem() =
    BatchResultItem(
        customId = customId,
        response = response?.body?.toChatResponse(),
        error = error?.toString(),
    )
