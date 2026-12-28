import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// One version for both apps: ../VERSION holds x.y.z. versionCode = x*10000 + y*100 + z, so it always rises with the version.
val appVersion = file("../../VERSION").readText().trim()
val (vMajor, vMinor, vPatch) = appVersion.split(".").map { it.toInt() }

android {
    namespace = "app.findingphone"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.findingphone"
        minSdk = 29
        // On purpose 34, not newer: apps targeting 35+ cannot turn off Do Not Disturb (overview section 5).
        targetSdk = 34
        versionCode = vMajor * 10000 + vMinor * 100 + vPatch
        versionName = appVersion
    }

    // Release signing comes from environment variables, so no key is ever in the repository.
    // Without them, assembleRelease makes an unsigned APK.
    val releaseKeystore = System.getenv("FP_KEYSTORE")
    if (releaseKeystore != null) {
        signingConfigs.create("release") {
            storeFile = file(releaseKeystore)
            storePassword = System.getenv("FP_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("FP_KEY_ALIAS") ?: "finding-phone"
            keyPassword = System.getenv("FP_KEYSTORE_PASSWORD")
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0") // QR scan, no Google services

    testImplementation("junit:junit:4.13.2")
}
