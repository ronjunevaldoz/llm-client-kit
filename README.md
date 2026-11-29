# llm-client-kit

A Kotlin Multiplatform client library for OpenAI, Anthropic, and Google Gemini, over each provider's
official REST API. Targets JVM, Android, iOS (arm64 + simulator arm64), JS, and WasmJs.

> Status: `0.2.0`, pre-1.0. Per SemVer, the public API may still change without a major
> version bump until `1.0.0` ships.

## Install

```kotlin
dependencies {
    implementation(platform("io.github.ronjunevaldoz:llm-client-kit-bom:0.2.0"))
    implementation("io.github.ronjunevaldoz:llm-client-kit-openai")
    implementation("io.github.ronjunevaldoz:llm-client-kit-anthropic")
    implementation("io.github.ronjunevaldoz:llm-client-kit-gemini")
}
```

Or without the BOM, pin each artifact's version directly:

```kotlin
dependencies {
    implementation("io.github.ronjunevaldoz:llm-client-kit-openai:0.2.0")
    implementation("io.github.ronjunevaldoz:llm-client-kit-anthropic:0.2.0")
    implementation("io.github.ronjunevaldoz:llm-client-kit-gemini:0.2.0")
}
```

## Modules

| Module | Purpose |
|---|---|
| `llm-client-kit-core` | Shared model types (`LlmMessage`, `ChatRequest`, `ChatResponse`, ...) and the `LlmClient` contract |
| `llm-client-kit-network` | Shared Ktor HTTP client + SSE parsing used by all providers |
| `llm-client-kit-openai` | `OpenAIClient`, plus embeddings/files/images/audio/batches/Responses clients |
| `llm-client-kit-anthropic` | `AnthropicClient`, plus files/batches clients, token counting, prompt caching |
| `llm-client-kit-gemini` | `GeminiClient` (GenerateContent chat, SSE streaming, tool calling, vision, model listing) |
| `llm-client-kit-bom` | Version-aligns all of the above |

## Usage

### Chat

```kotlin
val client = OpenAIClient(apiKey = "sk-...")
// or: val client = AnthropicClient(apiKey = "sk-ant-...", allowBrowserAccess = false)
// or: val client = GeminiClient(apiKey = "AIza...")

val response = client.chat(
    ChatRequest(
        model = "gpt-4o", // or "claude-3-5-sonnet-latest"
        messages = listOf(LlmMessage(LlmRole.USER, "Say hi.")),
    ),
)
println(response.message.content)
```

### Streaming

```kotlin
client.chatStream(request).collect { chunk ->
    print(chunk.delta)
    if (chunk.done) println()
}
```

### Tool calling

```kotlin
val weatherTool = ToolDefinition(
    name = "get_weather",
    description = "Get the current weather for a city",
    parameters = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") { putJsonObject("city") { put("type", "string") } }
    },
)

val response = client.chat(
    ChatRequest(
        model = "gpt-4o",
        messages = listOf(LlmMessage(LlmRole.USER, "Weather in Manila?")),
        tools = listOf(weatherTool),
    ),
)

response.message.toolCalls?.forEach { call ->
    // run the tool, then send the result back as a TOOL message
    val result = LlmMessage(LlmRole.TOOL, content = "28C, sunny", toolCallId = call.id)
}
```

### Vision

```kotlin
val response = client.chat(
    ChatRequest(
        model = "gpt-4o",
        messages = listOf(
            LlmMessage(
                role = LlmRole.USER,
                contentParts = listOf(
                    ContentPart.Text("What's in this image?"),
                    ContentPart.Image(ImageSource.Url("https://example.com/cat.png")),
                ),
            ),
        ),
    ),
)
```

### Provider-specific options

Common OpenAI/Anthropic-only knobs (`seed`, `response_format`, penalties, prompt-caching
metadata, ...) go through `providerOptions` instead of separate typed fields:

```kotlin
ChatRequest(
    model = "gpt-4o",
    messages = messages,
    providerOptions = buildJsonObject { put("seed", 42) },
)
```

### Other capabilities

| Capability | OpenAI | Anthropic |
|---|---|---|
| Chat + streaming | `OpenAIClient` | `AnthropicClient` |
| Tool calling | ✅ | ✅ |
| Vision | ✅ | ✅ |
| Models list | `OpenAIClient.listModels()` | `AnthropicClient.listModels()` |
| Files | `OpenAIFilesClient` | `AnthropicFilesClient` |
| Message batches | `OpenAIBatchClient` | `AnthropicBatchClient` |
| Embeddings | `OpenAIEmbeddingClient` | — (no first-party API) |
| Image generation | `OpenAIImageClient` | — (no API) |
| Audio (STT/TTS) | `OpenAIAudioClient` | — (no API) |
| Token counting | — (no REST endpoint) | `AnthropicClient.countTokens()` |
| Prompt caching | automatic, no client action | `LlmMessage.cacheBreakpoint` |
| Responses API | `OpenAIResponsesClient` | — (OpenAI-only API) |

### Ollama

`OpenAIClient.ollama()` targets a local Ollama daemon's OpenAI-compatible endpoint
(`http://localhost:11434/v1` by default, bearer token ignored):

```kotlin
val client = OpenAIClient.ollama() // or ollama(baseUrl = "...", apiKey = "...")
client.chat(ChatRequest(model = "llama3.2", messages = messages))
```

## API surface rules

- `explicitApi()` is enforced on every published module.
- Public API changes require `./gradlew apiDump`; CI's `apiCheck` blocks merge otherwise.
- Pre-1.0: breaking changes may ship without a major version bump, per SemVer §2.4.

## Build

```bash
./gradlew build           # compile + test all targets
./gradlew ktlintCheck detekt   # lint
./gradlew apiCheck         # binary compatibility

# opt-in live Ollama integration test (requires `ollama serve` running with the models pulled:
# llama3.2 for chat/stream/models, qwen2.5-coder for tool calling, llava for vision —
# override with OLLAMA_MODEL / OLLAMA_TOOL_MODEL / OLLAMA_VISION_MODEL)
OLLAMA_LIVE=1 ./gradlew :llm-client-kit-openai:jvmTest --tests "*OpenAIOllamaLiveTest*"
```

## License

Apache-2.0
