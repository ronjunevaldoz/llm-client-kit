package io.github.ronjunevaldoz.llmclient

/** A client for uploading and managing files a provider can reference from other requests. */
public interface FilesClient {
    /** Uploads [request] and returns the stored file's metadata. */
    public suspend fun uploadFile(request: FileUploadRequest): FileInfo

    /** Lists every file uploaded under this API key. */
    public suspend fun listFiles(): List<FileInfo>

    /** Fetches metadata for [fileId]. */
    public suspend fun retrieveFile(fileId: String): FileInfo

    /** Deletes [fileId]. Returns true if the provider confirms deletion. */
    public suspend fun deleteFile(fileId: String): Boolean

    /** Downloads the raw bytes of [fileId]. */
    public suspend fun downloadFileContent(fileId: String): ByteArray
}

/**
 * A file to upload. [purpose] is required by OpenAI (e.g. `"batch"`) and ignored by Anthropic,
 * which has no purpose concept.
 */
public data class FileUploadRequest(
    public val filename: String,
    public val content: ByteArray,
    public val mimeType: String,
    public val purpose: String? = null,
)

/** Metadata for a file stored with a provider. */
public data class FileInfo(
    public val id: String,
    public val filename: String? = null,
    public val sizeBytes: Long? = null,
    public val purpose: String? = null,
    public val createdAt: String? = null,
)
