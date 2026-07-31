package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.FileInfo
import io.github.ronjunevaldoz.llmclient.FileUploadRequest
import io.github.ronjunevaldoz.llmclient.FilesClient
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.network.createLlmHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess

private const val DEFAULT_PURPOSE = "batch"

/** [FilesClient] backed by OpenAI's official files REST API. */
public class OpenAIFilesClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.openai.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : FilesClient {
    override suspend fun uploadFile(request: FileUploadRequest): FileInfo =
        runCatching {
            val response =
                httpClient.post("$baseUrl/files") {
                    bearerAuth(apiKey)
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                append("purpose", request.purpose ?: DEFAULT_PURPOSE)
                                append(
                                    "file",
                                    request.content,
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
            response.body<OpenAIFileDto>().toFileInfo()
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun listFiles(): List<FileInfo> =
        runCatching {
            val response = httpClient.get("$baseUrl/files") { bearerAuth(apiKey) }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIFileListResponseDto>().data.map { it.toFileInfo() }
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun retrieveFile(fileId: String): FileInfo =
        runCatching {
            val response = httpClient.get("$baseUrl/files/$fileId") { bearerAuth(apiKey) }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIFileDto>().toFileInfo()
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun deleteFile(fileId: String): Boolean =
        runCatching {
            val response = httpClient.delete("$baseUrl/files/$fileId") { bearerAuth(apiKey) }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<OpenAIFileDeleteResponseDto>().deleted
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun downloadFileContent(fileId: String): ByteArray =
        runCatching {
            val response = httpClient.get("$baseUrl/files/$fileId/content") { bearerAuth(apiKey) }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<ByteArray>()
        }.getOrElse { throwable -> throw throwable.toLlmError() }
}

private fun OpenAIFileDto.toFileInfo() =
    FileInfo(id = id, filename = filename, sizeBytes = bytes, purpose = purpose, createdAt = createdAt?.toString())
