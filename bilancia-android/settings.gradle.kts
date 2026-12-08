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
rootProject.name = "BilanciaFit"

// Pure Kotlin logic: body composition, scale protocol decoding, trends. Tested without Android.
include(":engine")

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
