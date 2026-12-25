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
        targetSdk = 31
        versionCode = 4
        versionName = "1.4"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}