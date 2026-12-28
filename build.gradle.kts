plugins {
    // The Android plugin compiles Kotlin itself, so only the Compose compiler is added
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
}
