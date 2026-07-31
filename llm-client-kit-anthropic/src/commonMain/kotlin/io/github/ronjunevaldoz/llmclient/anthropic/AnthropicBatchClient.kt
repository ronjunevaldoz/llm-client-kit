package io.github.ronjunevaldoz.llmclient.anthropic

import io.github.ronjunevaldoz.llmclient.BatchClient
import io.github.ronjunevaldoz.llmclient.BatchInfo
import io.github.ronjunevaldoz.llmclient.BatchRequestCounts
import io.github.ronjunevaldoz.llmclient.BatchRequestItem
import io.github.ronjunevaldoz.llmclient.BatchResultItem
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.network.createLlmHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json

/** [BatchClient] backed by Anthropic's official Message Batches REST API. */
public class AnthropicBatchClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.anthropic.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : BatchClient {
    override suspend fun createBatch(requests: List<BatchRequestItem>): BatchInfo =
        runCatching {
            val response =
                httpClient.post("$baseUrl/messages/batches") {
                    anthropicHeaders(apiKey)
                    setBody(
                        AnthropicCreateBatchRequestDto(
                            requests =
                                requests.map {
                                    AnthropicBatchRequestItemDto(
                                        customId = it.customId,
                                        params = it.request.toRequestJson(stream = false),
                                    )
                                },
                        ),
                    )
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<AnthropicBatchDto>().toBatchInfo()
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun retrieveBatch(batchId: String): BatchInfo = fetchBatch(batchId).toBatchInfo()

    override suspend fun cancelBatch(batchId: String): BatchInfo =
        runCatching {
            val response =
                httpClient.post("$baseUrl/messages/batches/$batchId/cancel") {
                    anthropicHeaders(apiKey)
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<AnthropicBatchDto>().toBatchInfo()
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun listBatchResults(batchId: String): List<BatchResultItem> {
        val resultsUrl = fetchBatch(batchId).resultsUrl ?: return emptyList()
        val content =
            runCatching {
                val response = httpClient.get(resultsUrl) { anthropicHeaders(apiKey) }
                if (!response.status.isSuccess()) {
                    throw LlmError.ApiError(response.status.value, response.bodyAsText())
                }
                response.bodyAsText()
            }.getOrElse { throwable -> throw throwable.toLlmError() }
        return content
            .lineSequence()
            .filter { it.isNotBlank() }
            .map { Json.decodeFromString<AnthropicBatchResultLineDto>(it).toBatchResultItem() }
            .toList()
    }

    private suspend fun fetchBatch(batchId: String): AnthropicBatchDto =
        runCatching {
            val response = httpClient.get("$baseUrl/messages/batches/$batchId") { anthropicHeaders(apiKey) }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<AnthropicBatchDto>()
        }.getOrElse { throwable -> throw throwable.toLlmError() }
}

private fun AnthropicBatchDto.toBatchInfo() =
    BatchInfo(
        id = id,
        status = processingStatus,
        requestCounts =
            requestCounts?.let {
                BatchRequestCounts(
                    total = it.processing + it.succeeded + it.errored + it.canceled + it.expired,
                    completed = it.succeeded,
                    failed = it.errored + it.canceled + it.expired,
                )
            },
    )

private fun AnthropicBatchResultLineDto.toBatchResultItem() =
    BatchResultItem(
        customId = customId,
        response = if (result.type == "succeeded") result.message?.toChatResponse() else null,
        error = if (result.type != "succeeded") (result.error?.toString() ?: result.type) else null,
    )
