package io.github.ronjunevaldoz.llmclient

/** A provider-agnostic chat completion request. */
public data class ChatRequest(
    public val model: String,
    public val messages: List<LlmMessage>,
    public val temperature: Double? = null,
    public val maxTokens: Int? = null,
    public val tools: List<ToolDefinition>? = null,
    public val toolChoice: ToolChoice? = null,
)
