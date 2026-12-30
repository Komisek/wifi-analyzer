import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// MIT License — see LICENSE in the repository root.
// Copyright (c) 2026 Pavel Rypien

val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
}

fun signingValue(propertyKey: String, envKey: String): String? {
    val fromFile = keystoreProperties.getProperty(propertyKey)?.trim()?.takeIf { it.isNotEmpty() }
    val fromEnv = System.getenv(envKey)?.trim()?.takeIf { it.isNotEmpty() }
    return fromFile ?: fromEnv
}

fun resolveStoreFile(path: String): File {
    val candidate = File(path)
    return if (candidate.isAbsolute) candidate else rootProject.file(path)
}

val releaseStoreFilePath = signingValue("storeFile", "WIFI_ANALYZER_KEYSTORE")
val releaseStorePassword = signingValue("storePassword", "WIFI_ANALYZER_STORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "WIFI_ANALYZER_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "WIFI_ANALYZER_KEY_PASSWORD")
val releaseStoreFile = releaseStoreFilePath?.let { resolveStoreFile(it) }
val hasReleaseSigning = releaseStoreFile != null &&
    releaseStoreFile.exists() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

if (!hasReleaseSigning) {
    logger.warn(
        "Wi-Fi Analyzer: release signing is not configured. " +
            "Copy keystore.properties.example to keystore.properties or set " +
            "WIFI_ANALYZER_KEYSTORE / WIFI_ANALYZER_STORE_PASSWORD / " +
            "WIFI_ANALYZER_KEY_ALIAS / WIFI_ANALYZER_KEY_PASSWORD. " +
            "assembleRelease will produce an unsigned APK."
    )
}

android {
    namespace = "cz.wifianalyzer"
    compileSdk = 36

    defaultConfig {
        applicationId = "cz.wifianalyzer"
        minSdk = 31
        targetSdk = 36
        versionCode = 3
        versionName = "1.1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            // Git revision in the APK differs between a dirty local tree and a
            // tagged F-Droid checkout. Disable it so release artifacts stay comparable.
            vcsInfo {
                include = false
            }
        }
    }

    dependenciesInfo {
        // Play-only dependency metadata is signed with a Google key and is not
        // useful for F-Droid or reproducible APKs.
        includeInApk = false
        includeInBundle = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
