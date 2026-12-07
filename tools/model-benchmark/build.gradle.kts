/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 */
plugins {
    id("com.android.application") version "9.5.3"
}
android {
    namespace = "de.koehlerspeyer.games.kritzelguess.modelbenchmark"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    defaultConfig {
        applicationId = "de.koehlerspeyer.games.kritzelguess.modelbenchmark"
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "1"
        ndk { abiFilters += "arm64-v8a" }
    }
}
dependencies {
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")
}
