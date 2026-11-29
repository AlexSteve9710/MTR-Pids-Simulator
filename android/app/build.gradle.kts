plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "hk.mtr.pids"
    compileSdk = 36

    defaultConfig {
        applicationId = "hk.mtr.pids"
        minSdk = 24
        targetSdk = 36
        // Keep in step with the release tag: major*10000 + minor*100 + patch.
        versionCode = 10000
        versionName = "1.0.0"
    }

    signingConfigs {
        // One stable key for every build, committed on purpose: the default debug
        // keystore is machine-local, so CI released each APK with a different key and
        // updates failed with INSTALL_FAILED_UPDATE_INCOMPATIBLE. Demo key only —
        // replace it (and this password) before any store distribution.
        create("shared") {
            storeFile = rootProject.file("keystore/mtr-pids-release.jks")
            storePassword = "mtrpids"
            keyAlias = "mtr-pids"
            keyPassword = "mtrpids"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("shared")
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
