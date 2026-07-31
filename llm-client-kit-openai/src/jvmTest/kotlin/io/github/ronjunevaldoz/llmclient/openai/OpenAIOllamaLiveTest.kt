package io.github.ronjunevaldoz.llmclient.openai

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Opt-in integration test against a real local Ollama daemon. Skipped unless OLLAMA_LIVE=1 is
 * set, since it needs `ollama serve` running with the model pulled. Run with:
 * OLLAMA_LIVE=1 OLLAMA_MODEL=llama3.2 ./gradlew :llm-client-kit-openai:jvmTest --tests
 * "*OpenAIOllamaLiveTest*"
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
}
