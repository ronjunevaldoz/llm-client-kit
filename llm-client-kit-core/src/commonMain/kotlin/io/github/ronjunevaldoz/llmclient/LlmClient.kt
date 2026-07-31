package io.github.ronjunevaldoz.llmclient

import kotlinx.coroutines.flow.Flow

/** A chat-completion client implemented by each provider module (OpenAI, Anthropic, ...). */
public interface LlmClient {
    /** Sends [request] and returns the full response once the provider finishes generating it. */
    public suspend fun chat(request: ChatRequest): ChatResponse

    /** Sends [request] and emits each token as it streams in, ending with a [StreamChunk] where `done` is true. */
    public fun chatStream(request: ChatRequest): Flow<StreamChunk>
}
