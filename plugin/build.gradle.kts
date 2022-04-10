plugins {
    id("org.jetbrains.kotlin.jvm") version "1.7.0-dev-2971"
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
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable")
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin-api")
}
