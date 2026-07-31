package io.github.ronjunevaldoz.llmclient

/** Errors surfaced by an [LlmClient] implementation. */
public sealed class LlmError(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    /** The provider returned a non-2xx HTTP response. */
    public class ApiError(
        public val statusCode: Int,
        public val body: String,
    ) : LlmError("API error $statusCode: $body")

    /** The request failed before a response was received (connectivity, DNS, timeout). */
    public class NetworkError(
        cause: Throwable,
    ) : LlmError("Network error: ${cause.message}", cause)

    /** The response body could not be decoded into the expected shape. */
    public class SerializationError(
        cause: Throwable,
    ) : LlmError("Serialization error: ${cause.message}", cause)
}
