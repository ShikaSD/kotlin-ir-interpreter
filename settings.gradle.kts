rootProject.name = "ir-interpreter"

includeBuild("plugin")

include(":interpreter")

pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.pkg.jetbrains.space/kotlin/p/kotlin/dev/")
    }
}
