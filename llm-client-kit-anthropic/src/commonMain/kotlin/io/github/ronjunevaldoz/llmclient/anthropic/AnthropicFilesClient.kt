package io.github.ronjunevaldoz.llmclient.anthropic

import io.github.ronjunevaldoz.llmclient.FileInfo
import io.github.ronjunevaldoz.llmclient.FileUploadRequest
import io.github.ronjunevaldoz.llmclient.FilesClient
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.network.createLlmHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess

private const val FILES_API_BETA_HEADER = "files-api-2025-04-14"

/** [FilesClient] backed by Anthropic's official (beta) files REST API. */
public class AnthropicFilesClient(
    private val apiKey: String,
    private val baseUrl: String = "https://api.anthropic.com/v1",
    private val httpClient: HttpClient = createLlmHttpClient(),
) : FilesClient {
    override suspend fun uploadFile(request: FileUploadRequest): FileInfo =
        runCatching {
            val response =
                httpClient.post("$baseUrl/files") {
                    filesHeaders()
                    setBody(
                        MultiPartFormDataContent(
                            formData {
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
            response.body<AnthropicFileDto>().toFileInfo()
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun listFiles(): List<FileInfo> =
        runCatching {
            val response = httpClient.get("$baseUrl/files") { filesHeaders() }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<AnthropicFileListResponseDto>().data.map { it.toFileInfo() }
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun retrieveFile(fileId: String): FileInfo =
        runCatching {
            val response = httpClient.get("$baseUrl/files/$fileId") { filesHeaders() }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<AnthropicFileDto>().toFileInfo()
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun deleteFile(fileId: String): Boolean =
        runCatching {
            val response = httpClient.delete("$baseUrl/files/$fileId") { filesHeaders() }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<AnthropicFileDeleteResponseDto>()
            true
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    override suspend fun downloadFileContent(fileId: String): ByteArray =
        runCatching {
            val response = httpClient.get("$baseUrl/files/$fileId/content") { filesHeaders() }
            if (!response.status.isSuccess()) {
                throw LlmError.ApiError(response.status.value, response.bodyAsText())
            }
            response.body<ByteArray>()
        }.getOrElse { throwable -> throw throwable.toLlmError() }

    private fun HttpRequestBuilder.filesHeaders() {
        header("x-api-key", apiKey)
        header("anthropic-version", ANTHROPIC_VERSION)
        header("anthropic-beta", FILES_API_BETA_HEADER)
    }
}

private fun AnthropicFileDto.toFileInfo() =
    FileInfo(id = id, filename = filename, sizeBytes = sizeBytes, createdAt = createdAt)
