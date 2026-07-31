package io.github.ronjunevaldoz.llmclient

import kotlinx.serialization.json.JsonObject

/** A function the model may call, described as a JSON Schema. */
public data class ToolDefinition(
    public val name: String,
    public val description: String,
    public val parameters: JsonObject,
)

/** A request from the model to invoke [name] with [arguments] (a raw JSON object string). */
public data class ToolCall(
    public val id: String,
    public val name: String,
    public val arguments: String,
)

/** Controls whether and which tool the model must use. */
public sealed class ToolChoice {
    /** The model decides on its own whether to call a tool. */
    public data object Auto : ToolChoice()

    /** The model must not call any tool. */
    public data object None : ToolChoice()

    /** The model must call at least one tool. */
    public data object Required : ToolChoice()

    /** The model must call the tool named [name]. */
    public data class Specific(
        public val name: String,
    ) : ToolChoice()
}
