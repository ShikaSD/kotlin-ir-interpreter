plugins {
    kotlin("jvm") version "1.6.10"
    id("something.klib")
    id("com.android.application") version "7.1.2" apply false
}

buildscript {
    dependencies {
    }
}

allprojects {
    repositories {
        google()
        mavenCentral()
        maven("https://maven.pkg.jetbrains.space/kotlin/p/kotlin/dev/")
    }
}

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib")
}
