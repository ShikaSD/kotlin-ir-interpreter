plugins {
    id("org.jetbrains.kotlin.jvm")
}

dependencies {
    implementation(kotlin("stdlib"))
    implementation(kotlin("compiler"))
    implementation(project(":interpreter:model"))

    testImplementation("org.jetbrains.kotlin:kotlin-test")
}
