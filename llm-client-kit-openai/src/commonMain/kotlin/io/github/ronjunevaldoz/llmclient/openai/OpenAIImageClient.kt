package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.GeneratedImage
import io.github.ronjunevaldoz.llmclient.ImageGenerationClient
import io.github.ronjunevaldoz.llmclient.ImageGenerationRequest
import io.github.ronjunevaldoz.llmclient.LlmError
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

/** [ImageGenerationClient] backed by OpenAI's official images REST API. */
public class OpenAIImageClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.openai.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : ImageGenerationClient {
    override suspend fun generateImages(request: ImageGenerationRequest): List<GeneratedImage> =
        runCatching {
            val response =
                httpClient.post("$baseUrl/images/generations") {
                    bearerAuth(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(
                        OpenAIImageRequestDto(
                            prompt = request.prompt,
                            model = request.model,
                            n = request.n,
                            size = request.size,
                        ),
                    )
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIImageResponseDto>().data.map { it.toGeneratedImage() }
        }.getOrElse { throwable -> throw throwable.toLlmError() }
}

private fun OpenAIImageDataDto.toGeneratedImage(): GeneratedImage =
    when {
        url != null -> GeneratedImage.Url(url)
        else -> GeneratedImage.Base64(base64Json.orEmpty())
    }
