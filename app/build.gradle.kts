import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// API base URLs come from the untracked local.properties (or -P Gradle properties), never source.
//   touchgrass.apiBaseUrl         debug builds (default: the emulator's alias for your computer)
//   touchgrass.releaseApiBaseUrl  release builds (must be https://)
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun configValue(name: String): String? =
    (localProperties.getProperty(name) ?: providers.gradleProperty(name).orNull)?.trim()?.takeIf { it.isNotEmpty() }

val debugApiBaseUrl = configValue("touchgrass.apiBaseUrl") ?: "http://10.0.2.2:8080/"
// ".invalid" is reserved: a release build without a configured URL can't reach any real host.
val releaseApiBaseUrl = configValue("touchgrass.releaseApiBaseUrl") ?: "https://api.touchgrass.invalid/"
require(releaseApiBaseUrl.startsWith("https://")) {
    "touchgrass.releaseApiBaseUrl must use https:// (got $releaseApiBaseUrl)"
}

// Optional Google Maps SDK for Android key (untracked local.properties: MAPS_API_KEY=...).
// Without it the build still succeeds and Nearby Places shows a list instead of a map.
// Use an Android-restricted key (package com.touchgrass.app + your signing SHA-1, Maps SDK for
// Android only). It is NOT the server's Places key, which stays in backend/.env.
val mapsApiKey = configValue("MAPS_API_KEY") ?: ""

android {
    namespace = "com.touchgrass.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.touchgrass.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        buildConfigField("boolean", "MAPS_ENABLED", mapsApiKey.isNotEmpty().toString())
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$debugApiBaseUrl\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiBaseUrl\"")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        // android.util.Log etc. return defaults in JVM unit tests instead of throwing.
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    // Aligns kotlin-stdlib / -jdk7 / -jdk8 pulled in by AndroidX (fixes duplicate-class errors).
    implementation(platform("org.jetbrains.kotlin:kotlin-bom:1.8.22"))
    implementation(libs.appcompat)
    implementation(libs.recyclerview)
    // Map on Nearby Places, used only when MAPS_API_KEY is set. Maps SDK for Android has no
    // per-load charge for mobile, but a Google Cloud project with billing is needed to create a key.
    implementation(libs.play.services.maps)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
