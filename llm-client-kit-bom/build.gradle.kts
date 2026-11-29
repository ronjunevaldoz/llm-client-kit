import com.vanniktech.maven.publish.SonatypeHost

plugins {
    `java-platform`
    alias(libs.plugins.vanniktech.publish)
}

javaPlatform { allowDependencies() }

dependencies {
    constraints {
        api(projects.llmClientKitCore)
        api(projects.llmClientKitNetwork)
        api(projects.llmClientKitOpenai)
        api(projects.llmClientKitAnthropic)
        api(projects.llmClientKitGemini)
    }
}

mavenPublishing {
    publishToMavenCentral(SonatypeHost.CENTRAL_PORTAL, automaticRelease = true)
    signAllPublications()


    pom {
        name = "llm-client-kit-bom"
        description = "Bill of materials aligning llm-client-kit artifact versions."
        url = "https://github.com/ronjunevaldoz/llm-client-kit"
        inceptionYear = "2026"

        licenses {
            license {
                name = "Apache-2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0"
            }
        }

        developers {
            developer {
                id = "ronjunevaldoz"
                name = "Ron June Valdoz"
                url = "https://github.com/ronjunevaldoz"
            }
        }

        scm {
            url = "https://github.com/ronjunevaldoz/llm-client-kit"
            connection = "scm:git:git://github.com/ronjunevaldoz/llm-client-kit.git"
            developerConnection = "scm:git:ssh://git@github.com/ronjunevaldoz/llm-client-kit.git"
        }
    }
}
