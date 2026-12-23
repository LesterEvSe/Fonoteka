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

dependencies {
    // The app gives its own OkHttpClient to this module.
    api(libs.okhttp)
    implementation(libs.nanojson)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:${libs.versions.coroutines.get()}")

    testImplementation(libs.kotlin.test.junit)
}
