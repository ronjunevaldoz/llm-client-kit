package io.github.ronjunevaldoz.llmclient.gemini

import io.github.ronjunevaldoz.llmclient.ChatRequest
import io.github.ronjunevaldoz.llmclient.ContentPart
import io.github.ronjunevaldoz.llmclient.ImageSource
import io.github.ronjunevaldoz.llmclient.LlmError
import io.github.ronjunevaldoz.llmclient.LlmMessage
import io.github.ronjunevaldoz.llmclient.LlmRole
import io.github.ronjunevaldoz.llmclient.ToolCall
import io.github.ronjunevaldoz.llmclient.ToolChoice
import io.github.ronjunevaldoz.llmclient.ToolDefinition
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeminiClientTest {
    private fun mockHttpClient(engine: MockEngine): HttpClient =
        HttpClient(engine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

    @Test
    fun chatMapsResponseAndSystemInstruction() =
        runTest {
            var capturedBody = ""
            var capturedApiKey = ""
            val engine =
                MockEngine { request ->
                    capturedApiKey = request.headers["x-goog-api-key"].orEmpty()
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """
                            {
                              "responseId": "resp_1",
                              "modelVersion": "gemini-2.5-flash",
                              "candidates": [
                                {"content": {"role": "model", "parts": [{"text": "Hello from Gemini"}]}}
                              ],
                              "usageMetadata": {
                                "promptTokenCount": 10,
                                "candidatesTokenCount": 4,
                                "totalTokenCount": 14
                              }
                            }
                            """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val client = GeminiClient(apiKey = "gem-key", httpClient = mockHttpClient(engine))

            val response =
                client.chat(
                    ChatRequest(
                        model = "gemini-2.5-flash",
                        messages =
                            listOf(
                                LlmMessage(LlmRole.SYSTEM, "Be concise."),
                                LlmMessage(LlmRole.USER, "Say hi."),
                            ),
                        temperature = 0.2,
                        maxTokens = 256,
                    ),
                )

            assertEquals("gem-key", capturedApiKey)
            assertEquals("Hello from Gemini", response.message.content)
            assertEquals(14, response.usage?.totalTokens)
            val requestJson = Json.parseToJsonElement(capturedBody).jsonObject
            assertEquals(
                "Be concise.",
                requestJson["systemInstruction"]!!
                    .jsonObject["parts"]!!
                    .jsonArray[0]
                    .jsonObject["text"]!!
                    .jsonPrimitive.content,
            )
            assertEquals(1, requestJson["contents"]!!.jsonArray.size)
        }

    @Test
    fun chatSupportsToolCallsAndGroupedToolResponses() =
        runTest {
            var capturedBody = ""
            val engine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """
                            {
                              "candidates": [
                                {
                                  "content": {
                                    "role": "model",
                                    "parts": [
                                      {"functionCall": {"name": "batch_edit", "args": {"label": "Add lamp"}}}
                                    ]
                                  }
                                }
                              ]
                            }
                            """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val client = GeminiClient(apiKey = "gem-key", httpClient = mockHttpClient(engine))

            val response =
                client.chat(
                    ChatRequest(
                        model = "gemini-2.5-flash",
                        messages =
                            listOf(
                                LlmMessage(LlmRole.USER, "Inspect and add a lamp"),
                                LlmMessage(
                                    role = LlmRole.ASSISTANT,
                                    toolCalls =
                                        listOf(
                                            ToolCall(id = "call_1", name = "scene_summary", arguments = "{}"),
                                            ToolCall(id = "call_2", name = "screenshot", arguments = "{}"),
                                        ),
                                ),
                                LlmMessage(role = LlmRole.TOOL, content = "3 entities", toolCallId = "call_1"),
                                LlmMessage(
                                    role = LlmRole.TOOL,
                                    content = "captured",
                                    toolCallId = "call_2",
                                    contentParts =
                                        listOf(
                                            ContentPart.Image(ImageSource.Base64("image/png", "iVBORw==")),
                                        ),
                                ),
                            ),
                        tools =
                            listOf(
                                ToolDefinition(
                                    name = "batch_edit",
                                    description = "Edits scene",
                                    parameters =
                                        buildJsonObject {
                                            put("type", "object")
                                            put("additionalProperties", false)
                                            putJsonObject("properties") {
                                                putJsonObject("label") { put("type", "string") }
                                            }
                                        },
                                ),
                            ),
                        toolChoice = ToolChoice.Auto,
                    ),
                )

            val calls = response.message.toolCalls.orEmpty()
            assertEquals(1, calls.size)
            assertEquals("batch_edit", calls[0].name)
            val requestJson = Json.parseToJsonElement(capturedBody).jsonObject
            // Consecutive TOOL messages merge into one user content entry.
            val contents = requestJson["contents"]!!.jsonArray
            assertEquals(3, contents.size)
            val toolParts = contents[2].jsonObject["parts"]!!.jsonArray
            assertEquals(3, toolParts.size)
            assertEquals(
                "scene_summary",
                toolParts[0]
                    .jsonObject["functionResponse"]!!
                    .jsonObject["name"]!!
                    .jsonPrimitive.content,
            )
            assertEquals(
                "screenshot",
                toolParts[1]
                    .jsonObject["functionResponse"]!!
                    .jsonObject["name"]!!
                    .jsonPrimitive.content,
            )
            assertEquals(
                "image/png",
                toolParts[2]
                    .jsonObject["inlineData"]!!
                    .jsonObject["mimeType"]!!
                    .jsonPrimitive.content,
            )
            // additionalProperties is stripped from Gemini schema.
            val params =
                requestJson["tools"]!!
                    .jsonArray[0]
                    .jsonObject["functionDeclarations"]!!
                    .jsonArray[0]
                    .jsonObject["parameters"]!!
                    .jsonObject
            assertNull(params["additionalProperties"])
        }

    @Test
    fun chatStreamEmitsTextAndToolCallDeltas() =
        runTest {
            val ssePayload =
                listOf(
                    """data: {"candidates":[{"content":{"role":"model","parts":[{"text":"Hello "}]}}]}""",
                    """data: {"candidates":[{"content":{"role":"model","parts":[""" +
                        """{"text":"world"},{"functionCall":{"name":"save","args":{}}}]}}]}""",
                ).joinToString("\n\n") + "\n"
            val engine =
                MockEngine { _ ->
                    respond(
                        content = ssePayload,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "text/event-stream"),
                    )
                }
            val client = GeminiClient(apiKey = "gem-key", httpClient = mockHttpClient(engine))

            val chunks =
                client
                    .chatStream(
                        ChatRequest(
                            model = "gemini-2.5-flash",
                            messages = listOf(LlmMessage(LlmRole.USER, "Hi")),
                        ),
                    ).toList()

            assertEquals("Hello world", chunks.joinToString("") { it.delta })
            val toolDelta = chunks.firstNotNullOfOrNull { it.toolCallDelta }
            assertEquals("save", toolDelta?.name)
            assertTrue(chunks.last().done)
        }

    @Test
    fun listModelsStripsModelsPrefixAndThrowsApiErrorOnFailure() =
        runTest {
            val okEngine =
                MockEngine { _ ->
                    respond(
                        content =
                            """{"models":[{"name":"models/gemini-2.5-flash","displayName":"Gemini 2.5 Flash"}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val models = GeminiClient(apiKey = "gem-key", httpClient = mockHttpClient(okEngine)).listModels()
            assertEquals(1, models.size)
            assertEquals("gemini-2.5-flash", models[0].id)

            val errEngine =
                MockEngine { _ ->
                    respond(
                        content = """{"error":{"message":"API key not valid"}}""",
                        status = HttpStatusCode.Unauthorized,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val error =
                assertFailsWith<LlmError.ApiError> {
                    GeminiClient(apiKey = "bad", httpClient = mockHttpClient(errEngine)).listModels()
                }
            assertEquals(401, error.statusCode)
        }
}
