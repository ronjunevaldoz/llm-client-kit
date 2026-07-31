package io.github.ronjunevaldoz.llmclient

/** A client that generates images from a text prompt. */
public interface ImageGenerationClient {
    /** Generates one or more images for [request]. */
    public suspend fun generateImages(request: ImageGenerationRequest): List<GeneratedImage>
}

/** A request to generate one or more images from [prompt]. */
public data class ImageGenerationRequest(
    public val prompt: String,
    public val model: String? = null,
    public val n: Int? = null,
    public val size: String? = null,
)

/** One generated image, either hosted at a [Url] or returned inline as [Base64]. */
public sealed class GeneratedImage {
    /** A remote URL where the generated image can be downloaded. */
    public data class Url(
        public val url: String,
    ) : GeneratedImage()

    /** The generated image, inline as base64-encoded bytes. */
    public data class Base64(
        public val data: String,
    ) : GeneratedImage()
}
