package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.EmbeddingClient
import io.github.ronjunevaldoz.llmclient.EmbeddingRequest
import io.github.ronjunevaldoz.llmclient.EmbeddingResponse
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.Usage
import io.github.ronjunevaldoz.llmclient.network.createLlmHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess

/** [EmbeddingClient] backed by OpenAI's official embeddings REST API. */
public class OpenAIEmbeddingClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.openai.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : EmbeddingClient {
    override suspend fun embed(request: EmbeddingRequest): EmbeddingResponse =
        runCatching {
            val response =
                httpClient.post("$baseUrl/embeddings") {
                    bearerAuth(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(OpenAIEmbeddingRequestDto(model = request.model, input = request.input))
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIEmbeddingResponseDto>().toEmbeddingResponse()
        }.getOrElse { throwable ->
            throw throwable.toLlmError()
        }
}

private fun OpenAIEmbeddingResponseDto.toEmbeddingResponse() =
    EmbeddingResponse(
        model = model,
        embeddings = data.sortedBy { it.index }.map { it.embedding },
        usage = usage?.let { Usage(it.promptTokens, completionTokens = 0, it.totalTokens) },
    )
