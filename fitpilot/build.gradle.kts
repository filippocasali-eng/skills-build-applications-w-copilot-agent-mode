// Full build (Android SDK available): every plugin is declared once here so AGP and the Kotlin
// Gradle plugin share one classloader. JVM-only environments use build-engine.gradle.kts instead
// (selected in settings.gradle.kts).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kover) apply false
}
