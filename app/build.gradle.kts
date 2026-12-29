plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.example.tablethome"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.tablethome"
        minSdk = 26
        targetSdk = 35
        versionCode = 8
        versionName = "1.8"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}