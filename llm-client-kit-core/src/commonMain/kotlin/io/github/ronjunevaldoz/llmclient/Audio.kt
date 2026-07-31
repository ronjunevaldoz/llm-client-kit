package io.github.ronjunevaldoz.llmclient

/** A client for speech-to-text and text-to-speech. */
public interface AudioClient {
    /** Transcribes [request] into text. */
    public suspend fun transcribe(request: TranscriptionRequest): TranscriptionResult

    /** Synthesizes [request] into raw audio bytes, encoded per [SpeechRequest.responseFormat]. */
    public suspend fun synthesizeSpeech(request: SpeechRequest): ByteArray
}

/** An audio file to transcribe. */
public data class TranscriptionRequest(
    public val audio: ByteArray,
    public val filename: String,
    public val mimeType: String,
    public val model: String,
    public val language: String? = null,
    public val prompt: String? = null,
)

/** The transcribed text. */
public data class TranscriptionResult(
    public val text: String,
)

/** A request to synthesize [input] as speech using [voice]. [responseFormat] defaults to the provider's own default. */
public data class SpeechRequest(
    public val input: String,
    public val model: String,
    public val voice: String,
    public val responseFormat: String? = null,
)
