pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "FitPilotAI"

// Pure Kotlin/JVM domain module: training, progression, recovery, analytics, nutrition, coach engines.
include(":engine")

// The Android app module needs the Android SDK. Environments without it (e.g. a JVM-only sandbox)
// can still build and test the engine with -PengineOnly=true or when no SDK is configured.
val localProps = java.util.Properties().apply {
    val f = file("local.properties"); if (f.exists()) f.inputStream().use { load(it) }
}
val sdkAvailable = System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null ||
    localProps.getProperty("sdk.dir") != null
if (sdkAvailable && providers.gradleProperty("engineOnly").orNull != "true") {
    include(":app")
} else {
    rootProject.buildFileName = "build-engine.gradle.kts"
}
