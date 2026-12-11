// Top-level build file. Module configuration lives in core/ and app/.
// AGP 9 compiles Kotlin itself ("built-in Kotlin"), so there is no kotlin-android plugin.
// Declaring the Kotlin JVM plugin here also pins the Kotlin version used across the build.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
