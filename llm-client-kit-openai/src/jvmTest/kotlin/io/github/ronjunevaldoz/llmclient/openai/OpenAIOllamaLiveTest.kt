package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ContentPart
import io.github.ronjunevaldoz.llmclient.ImageSource
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolDefinition
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.test.Test
import kotlin.test.assertTrue

// 1x1 red pixel PNG, used only to exercise the vision request path.
private const val ONE_PIXEL_RED_PNG_BASE64 =
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="

/**
 * Opt-in integration test against a real local Ollama daemon. Skipped unless OLLAMA_LIVE=1 is
 * set, since it needs `ollama serve` running with the models pulled (defaults: llama3.2 for
 * chat/stream/models, qwen2.5-coder for tool calling, llava for vision — override with
 * OLLAMA_MODEL/OLLAMA_TOOL_MODEL/OLLAMA_VISION_MODEL). Run with:
 * OLLAMA_LIVE=1 ./gradlew :llm-client-kit-openai:jvmTest --tests "*OpenAIOllamaLiveTest*"
 */
class OpenAIOllamaLiveTest {
    private val model = System.getenv("OLLAMA_MODEL") ?: "llama3.2"
    private val client by lazy {
        OpenAIClient.ollama(
            baseUrl =
                System.getenv("OLLAMA_BASE_URL") ?: "http://localhost:11434/v1",
        )
    }

    @Test
    fun `live ollama chat completion`() =
        runTest {
            if (System.getenv("OLLAMA_LIVE") != "1") return@runTest

            val response =
                client.chat(
                    ChatRequest(
                        model = model,
                        messages = listOf(LlmMessage(LlmRole.USER, "Reply with just the word: pong")),
                    ),
                )

            assertTrue(response.message.content?.isNotBlank() == true)
        }

    @Test
    fun `live ollama streaming chat`() =
        runTest {
            if (System.getenv("OLLAMA_LIVE") != "1") return@runTest

            val chunks =
                client
                    .chatStream(
                        ChatRequest(model = model, messages = listOf(LlmMessage(LlmRole.USER, "Count from 1 to 3"))),
                    ).toList()

            assertTrue(chunks.isNotEmpty())
        }

    @Test
    fun `live ollama list models`() =
        runTest {
            if (System.getenv("OLLAMA_LIVE") != "1") return@runTest

            val models = client.listModels()

            assertTrue(models.isNotEmpty())
        }

    @Test
    fun `live ollama tool calling`() =
        runTest {
            if (System.getenv("OLLAMA_LIVE") != "1") return@runTest
            val toolModel = System.getenv("OLLAMA_TOOL_MODEL") ?: "qwen2.5-coder"

            val response =
                client.chat(
                    ChatRequest(
                        model = toolModel,
                        messages = listOf(LlmMessage(LlmRole.USER, "What's the weather in Manila? Use the tool.")),
                        tools =
                            listOf(
                                ToolDefinition(
                                    name = "get_weather",
                                    description = "Get current weather for a city",
                                    parameters =
                                        buildJsonObject {
                                            put("type", "object")
                                            putJsonObject("properties") {
                                                putJsonObject("city") { put("type", "string") }
                                            }
                                        },
                                ),
                            ),
                    ),
                )

            assertTrue(
                response.message.toolCalls?.isNotEmpty() == true || response.message.content?.isNotBlank() == true,
            )
        }

    @Test
    fun `live ollama vision`() =
        runTest {
            if (System.getenv("OLLAMA_LIVE") != "1") return@runTest
            val visionModel = System.getenv("OLLAMA_VISION_MODEL") ?: "llava"

            val response =
                client.chat(
                    ChatRequest(
                        model = visionModel,
                        messages =
                            listOf(
                                LlmMessage(
                                    role = LlmRole.USER,
                                    contentParts =
                                        listOf(
                                            ContentPart.Text("What color is this image? One word."),
                                            ContentPart.Image(
                                                ImageSource.Base64(
                                                    mediaType = "image/png",
                                                    data = ONE_PIXEL_RED_PNG_BASE64,
                                                ),
                                            ),
                                        ),
                                ),
                            ),
                    ),
                )

            assertTrue(response.message.content?.isNotBlank() == true)
        }
}
