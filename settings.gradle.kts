rootProject.name = "llm-client-kit"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

include(":llm-client-kit-core")
include(":llm-client-kit-network")
include(":llm-client-kit-openai")
include(":llm-client-kit-anthropic")
include(":llm-client-kit-gemini")
include(":llm-client-kit-bom")
