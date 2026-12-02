plugins {
    alias(libs.plugins.android.application)
}

// Watch Face Format (WFF) watch face: a resource-only APK (no code, no dependencies).
// Installs and runs independently of :app; it only shares the repo and version catalog.
android {
    namespace = "dev.shirk.planetaryhours.watchface"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.shirk.planetaryhours.watchface"
        minSdk = 36 // Wear OS 6+, which supports WFF version 4
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            // Nothing is kept, so R8 strips the generated R classes and the release APK has no dex.
            isMinifyEnabled = true
        }
    }
}

// AGP 9's built-in Kotlin adds kotlin-stdlib to every module; a WFF APK must ship no dex at all.
// Scoped to the APK's classpaths so tool configurations (lint, R8) keep their own Kotlin.
configurations.matching {
    it.name.endsWith("RuntimeClasspath") || it.name.endsWith("CompileClasspath")
}.configureEach {
    exclude(group = "org.jetbrains.kotlin")
    exclude(group = "org.jetbrains", module = "annotations")
}
