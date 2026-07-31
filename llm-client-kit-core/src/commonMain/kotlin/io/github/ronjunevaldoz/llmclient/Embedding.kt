package io.github.ronjunevaldoz.llmclient

/** A client that turns text into vector embeddings. */
public interface EmbeddingClient {
    /** Embeds every string in [EmbeddingRequest.input], in order. */
    public suspend fun embed(request: EmbeddingRequest): EmbeddingResponse
}

/** A request to embed one or more pieces of text with [model]. */
public data class EmbeddingRequest(
    public val model: String,
    public val input: List<String>,
)

/** [embeddings] is ordered to match [EmbeddingRequest.input]. */
public data class EmbeddingResponse(
    public val model: String,
    public val embeddings: List<List<Double>>,
    public val usage: Usage?,
)
