import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Plain Kotlin, no Android code, so that it can be tested on the laptop.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}
