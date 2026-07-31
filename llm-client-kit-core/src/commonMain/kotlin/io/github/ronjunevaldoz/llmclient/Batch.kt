package io.github.ronjunevaldoz.llmclient

/** A client for submitting many chat requests as one asynchronous, discounted batch job. */
public interface BatchClient {
    /** Submits [requests] as a new batch job. */
    public suspend fun createBatch(requests: List<BatchRequestItem>): BatchInfo

    /** Fetches the current status of [batchId]. */
    public suspend fun retrieveBatch(batchId: String): BatchInfo

    /** Fetches results for [batchId]. Only meaningful once the batch has finished processing. */
    public suspend fun listBatchResults(batchId: String): List<BatchResultItem>

    /** Requests cancellation of [batchId]. */
    public suspend fun cancelBatch(batchId: String): BatchInfo
}

/** One request in a batch, identified by the caller's own [customId] so results can be matched back. */
public data class BatchRequestItem(
    public val customId: String,
    public val request: ChatRequest,
)

/** Status of a batch job. [status] is the provider's own raw status string. */
public data class BatchInfo(
    public val id: String,
    public val status: String,
    public val requestCounts: BatchRequestCounts? = null,
)

/** How many of a batch's requests are in each state. */
public data class BatchRequestCounts(
    public val total: Int,
    public val completed: Int,
    public val failed: Int,
)

/** The result for one [customId] in a completed batch — either a [response] or an [error], never both. */
public data class BatchResultItem(
    public val customId: String,
    public val response: ChatResponse? = null,
    public val error: String? = null,
)
