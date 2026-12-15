import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// La app de viajes a observar sale de local.properties (target.package y target.brand), no del repo.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val targetPackage: String = localProperties.getProperty("target.package") ?: "com.example.driver"
val targetBrand: String = localProperties.getProperty("target.brand") ?: "Acme"

android {
    namespace = "ar.viajes.probe"
    compileSdk = 36

    defaultConfig {
        applicationId = "ar.viajes.probe"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1-sonda"
        buildConfigField("String", "TARGET_PACKAGE", "\"$targetPackage\"")
        buildConfigField("String", "TARGET_BRAND", "\"$targetBrand\"")
        manifestPlaceholders["targetPackage"] = targetPackage
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { buildConfig = true }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
}
