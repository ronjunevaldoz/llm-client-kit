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
    public val toolCallDelta: ToolCallDelta? = null,
)

/**
 * One incremental piece of a tool call being streamed. [index] identifies which parallel tool
 * call this piece belongs to; [id] and [name] are only present on the first delta for that index.
 */
public data class ToolCallDelta(
    public val index: Int,
    public val id: String? = null,
    public val name: String? = null,
    public val argumentsDelta: String? = null,
)
