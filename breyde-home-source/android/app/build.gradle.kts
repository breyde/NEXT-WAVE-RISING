plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.breyde.home"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.breyde.home"
        minSdk = 26
        targetSdk = 35
        versionCode = 29
        versionName = "1.3.7"
    }
    signingConfigs {
        create("breydeStable") {
            storeFile = file(System.getenv("BREYDE_KEYSTORE_FILE") ?: error("BREYDE_KEYSTORE_FILE is required for release signing"))
            storePassword = System.getenv("BREYDE_STORE_PASSWORD") ?: error("BREYDE_STORE_PASSWORD is required")
            keyAlias = System.getenv("BREYDE_KEY_ALIAS") ?: error("BREYDE_KEY_ALIAS is required")
            keyPassword = System.getenv("BREYDE_KEY_PASSWORD") ?: error("BREYDE_KEY_PASSWORD is required")
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("breydeStable")
            isMinifyEnabled = false
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
