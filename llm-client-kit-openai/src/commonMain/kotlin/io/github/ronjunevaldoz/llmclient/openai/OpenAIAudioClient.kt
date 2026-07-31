package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.AudioClient
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.SpeechRequest
import io.github.ronjunevaldoz.llmclient.TranscriptionRequest
import io.github.ronjunevaldoz.llmclient.TranscriptionResult
import io.github.ronjunevaldoz.llmclient.network.createLlmHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess

/** [AudioClient] backed by OpenAI's official audio REST API. */
public class OpenAIAudioClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.openai.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : AudioClient {
    override suspend fun transcribe(request: TranscriptionRequest): TranscriptionResult =
        runCatching {
            val response =
                httpClient.post("$baseUrl/audio/transcriptions") {
                    bearerAuth(apiKey)
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                append("model", request.model)
                                request.language?.let { append("language", it) }
                                request.prompt?.let { append("prompt", it) }
                                append(
                                    "file",
                                    request.audio,
                                    Headers.build {
                                        append(HttpHeaders.ContentType, request.mimeType)
                                        append(HttpHeaders.ContentDisposition, "filename=\"${request.filename}\"")
                                    },
                                )
                            },
                        ),
                    )
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            TranscriptionResult(text = response.body<OpenAITranscriptionResponseDto>().text)
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun synthesizeSpeech(request: SpeechRequest): ByteArray =
        runCatching {
            val response =
                httpClient.post("$baseUrl/audio/speech") {
                    bearerAuth(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(
                        OpenAISpeechRequestDto(
                            model = request.model,
                            input = request.input,
                            voice = request.voice,
                            responseFormat = request.responseFormat,
                        ),
                    )
                }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<ByteArray>()
        }.getOrElse { throwable -> throw throwable.toLlmError() }
}
