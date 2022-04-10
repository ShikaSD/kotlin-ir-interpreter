plugins {
    id("org.jetbrains.kotlin.jvm")
    id("something.klib")
}

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib")
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable")

    testImplementation("org.jetbrains.kotlin:kotlin-test")
}
