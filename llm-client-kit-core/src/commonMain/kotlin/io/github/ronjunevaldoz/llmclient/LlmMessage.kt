package io.github.ronjunevaldoz.llmclient

/** The role a [LlmMessage] was authored as, in the shape both OpenAI and Anthropic expect. */
public enum class LlmRole {
    SYSTEM,
    USER,
    ASSISTANT,
}

/** A single turn in a chat conversation. */
public data class LlmMessage(
    public val role: LlmRole,
    public val content: String,
)
