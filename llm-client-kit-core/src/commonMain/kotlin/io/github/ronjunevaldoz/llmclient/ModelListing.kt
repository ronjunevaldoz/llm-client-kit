package io.github.ronjunevaldoz.llmclient

/** A client that can list the models available to it. */
public interface ModelListingClient {
    /** Returns every model the provider makes available to this API key. */
    public suspend fun listModels(): List<ModelInfo>
}

/** One model available from a provider. [createdAt] is the provider's raw timestamp string. */
public data class ModelInfo(
    public val id: String,
    public val ownedBy: String? = null,
    public val createdAt: String? = null,
)
