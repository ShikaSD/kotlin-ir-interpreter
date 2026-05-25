rootProject.name = "ir-interpreter"

includeBuild("plugin")

include(":interpreter")
include(":interpreter:model")
include(":benchmarks")

val importAndroid = System.getProperty("idea.platform.prefix") != "Idea"
if (importAndroid) {
    include(":testapp")
}

pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        maven("https://maven.pkg.jetbrains.space/kotlin/p/kotlin/dev/")
    }
}
