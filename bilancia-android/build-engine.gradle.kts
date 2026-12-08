// Used when no Android SDK is available: only the pure-Kotlin engine module is built and tested.
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
}
