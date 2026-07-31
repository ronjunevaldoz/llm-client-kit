package io.github.ronjunevaldoz.llmclient

import kotlinx.serialization.json.JsonObject

/**
 * A provider-agnostic chat completion request.
 *
 * [providerOptions] is a raw passthrough merged into the request body for whichever provider
 * handles it — an escape hatch for knobs that only one provider supports (`seed`,
 * `response_format`, penalty params, `logprobs`, `n`, ...) rather than modeling every
 * incidental, provider-specific parameter as its own field here.
 */
public data class ChatRequest(
    public val model: String,
    public val messages: List<LlmMessage>,
    public val temperature: Double? = null,
    public val maxTokens: Int? = null,
    public val topP: Double? = null,
    public val stopSequences: List<String>? = null,
    public val tools: List<ToolDefinition>? = null,
    public val toolChoice: ToolChoice? = null,
    public val providerOptions: JsonObject? = null,
)
