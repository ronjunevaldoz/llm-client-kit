package io.github.ronjunevaldoz.llmclient

/** The role a [LlmMessage] was authored as, in the shape both OpenAI and Anthropic expect. */
public enum class LlmRole {
    SYSTEM,
    USER,
    ASSISTANT,
    TOOL,
}

/**
 * A single turn in a chat conversation.
 *
 * [content] is null on an ASSISTANT message that only requests tool calls. [toolCalls] is set
 * only on such an ASSISTANT message. [toolCallId] is set only on a TOOL message, naming which
 * [ToolCall.id] this message answers. [contentParts], when set, takes precedence over [content]
 * and lets a USER message mix text and images for vision-capable models. [cacheBreakpoint] marks
 * this message as a prompt-caching boundary on providers that support it (Anthropic); providers
 * without that concept ignore it.
 */
public data class LlmMessage(
    public val role: LlmRole,
    public val content: String? = null,
    public val contentParts: List<ContentPart>? = null,
    public val toolCalls: List<ToolCall>? = null,
    public val toolCallId: String? = null,
    public val cacheBreakpoint: Boolean = false,
)
