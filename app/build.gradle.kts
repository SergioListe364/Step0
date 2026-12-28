import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Firma de release: la clave y sus contraseñas nunca van al repositorio.
// Se leen de keystore.properties (ignorado por git) o de variables de entorno.
val firma = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun datoFirma(clave: String, entorno: String): String? =
    firma.getProperty(clave) ?: System.getenv(entorno)
val keystorePath = datoFirma("storeFile", "STEP0_KEYSTORE")

android {
    namespace = "io.github.sergioliste364.step0"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.sergioliste364.step0"
        minSdk = 26
        targetSdk = 37
        versionCode = 18
        versionName = "2.0"
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = rootProject.file(keystorePath)
                storePassword = datoFirma("storePassword", "STEP0_KEYSTORE_PASSWORD")
                keyAlias = datoFirma("keyAlias", "STEP0_KEY_ALIAS")
                keyPassword = datoFirma("keyPassword", "STEP0_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    // Permite elegir el idioma de Step0 en los ajustes de Android.
    androidResources {
        generateLocaleConfig = true
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.ui.tooling.preview)
    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
