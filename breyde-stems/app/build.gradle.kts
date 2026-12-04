plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.breyde.stems"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.breyde.stems"
        minSdk = 29
        targetSdk = 35
        versionCode = 5
        versionName = "0.4.1"
        ndkVersion = "27.2.12479018"
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DSDENGINE_JNI=ON",
                    "-DSDENGINE_JNI_CLASS=com/breyde/stems/NativeEngine"
                )
                cppFlags += listOf("-std=c++17")
            }
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("BREYDE_STEMS_KEYSTORE_PATH") ?: "missing-release-key.jks")
            storePassword = System.getenv("BREYDE_STEMS_STORE_PASSWORD") ?: ""
            keyAlias = System.getenv("BREYDE_STEMS_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("BREYDE_STEMS_KEY_PASSWORD") ?: ""
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    buildFeatures { compose = true }
    buildTypes {
        debug { isMinifyEnabled = false }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
}
