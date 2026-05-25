plugins {
    id("org.jetbrains.kotlin.jvm") version "1.6.10"
    `java-gradle-plugin`
    `kotlin-dsl`
}

allprojects {
    repositories {
        mavenCentral()
        maven("https://maven.pkg.jetbrains.space/kotlin/p/kotlin/dev/")
    }
}

gradlePlugin {
    plugins {
        create("klibPlugin") {
            id = "something.klib"
            implementationClass = "KlibCompilationPlugin"
        }
    }
}

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib")
    implementation("org.jetbrains.kotlin:kotlin-compiler")
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin-api")

    val ktor_version = "2.0.0"
    implementation("io.ktor:ktor-server-core:$ktor_version")
    implementation("io.ktor:ktor-server-netty:$ktor_version")
    implementation("io.ktor:ktor-server-websockets:$ktor_version")
}
