package io.github.ronjunevaldoz.llmclient

/** One piece of a multi-part message. Set [LlmMessage.contentParts] to mix text and images. */
public sealed class ContentPart {
    /** Plain text. */
    public data class Text(
        public val text: String,
    ) : ContentPart()

    /** An image at [source]. */
    public data class Image(
        public val source: ImageSource,
    ) : ContentPart()
}

/** Where an image lives — a remote URL, or inline base64-encoded bytes. */
public sealed class ImageSource {
    /** A publicly reachable image URL. */
    public data class Url(
        public val url: String,
    ) : ImageSource()

    /** Inline image bytes, base64-encoded, with their [mediaType] (e.g. `image/png`). */
    public data class Base64(
        public val mediaType: String,
        public val data: String,
    ) : ImageSource()
}
