package io.github.ronjunevaldoz.llmclient

/** A completed, non-streaming chat response. */
public data class ChatResponse(
    public val id: String,
    public val model: String,
    public val message: LlmMessage,
    public val usage: Usage?,
)

/** Token accounting reported by the provider for a single request. */
public data class Usage(
    public val promptTokens: Int,
    public val completionTokens: Int,
    public val totalTokens: Int,
)

/** One incremental piece of a streamed chat response. */
public data class StreamChunk(
    public val delta: String,
    public val done: Boolean,
)
