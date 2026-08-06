plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "1.9.25"
    id("org.jetbrains.intellij") version "1.17.4"
}

group = "com.micompress"
version = "0.1.0"

repositories {
    mavenCentral()
}

// See https://plugins.jetbrains.com/docs/intellij/tools-gradle-intellij-plugin.html
intellij {
    version.set("2023.3")
    type.set("IC") // IntelliJ IDEA Community
}

kotlin {
    jvmToolchain(17)
}

tasks {
    patchPluginXml {
        sinceBuild.set("233")
        untilBuild.set("251.*")
    }

    // Set the JETBRAINS_TOKEN env var (Marketplace → My Tokens) before publishing:
    //   ./gradlew publishPlugin
    publishPlugin {
        token.set(System.getenv("JETBRAINS_TOKEN"))
    }
}
