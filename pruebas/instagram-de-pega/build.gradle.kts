plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.instagram.android"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.instagram.android"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "pega"
    }
}
