import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// La app de viajes que se observa no está escrita en el repo: se toma de local.properties
// (target.package y target.brand, ver README). Sin eso se compila con una app ficticia, que
// nunca aparece en pantalla, así que el semáforo no evalúa nada.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val targetPackage: String = localProperties.getProperty("target.package") ?: "com.example.driver"
val targetBrand: String = localProperties.getProperty("target.brand") ?: "Acme"
if (localProperties.getProperty("target.package") == null) {
    logger.warn("Semáforo: falta target.package en local.properties; se compila con una app ficticia.")
}

android {
    namespace = "ar.viajes.semaforo"
    compileSdk = 36

    defaultConfig {
        applicationId = "ar.viajes.semaforo"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "TARGET_PACKAGE", "\"$targetPackage\"")
        buildConfigField("String", "TARGET_BRAND", "\"$targetBrand\"")
        manifestPlaceholders["targetPackage"] = targetPackage
    }

    buildTypes {
        release {
            // R8: achica y optimiza el código y saca recursos sin usar. ML Kit, kotlinx.serialization,
            // coroutines y Compose traen sus propias reglas; las del proyecto están en proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Solo la arquitectura del teléfono (arm64, también la de los emuladores en Mac con Apple Silicon):
            // saca las librerías nativas del OCR para x86, x86_64 y armeabi-v7a. El debug las conserva todas,
            // así corre en un emulador x86_64 (por ejemplo el de un runner de CI).
            ndk { abiFilters += "arm64-v8a" }
        }
        // Igual que release (R8, sin logs de debug) pero firmado con la clave de debug y perfilable desde adb:
        // es el que se instala para medir con Perfetto. Ver docs/performance.md.
        create("perf") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// Reportes de estabilidad y métricas del compilador de Compose, solo si se piden:
// ./gradlew :app:assembleRelease -PcomposeReports  →  app/build/compose_reports y compose_metrics.
if (providers.gradleProperty("composeReports").isPresent) {
    composeCompiler {
        reportsDestination.set(layout.buildDirectory.dir("compose_reports"))
        metricsDestination.set(layout.buildDirectory.dir("compose_metrics"))
    }
}

dependencies {
    ktlintRuleset(libs.compose.rules.ktlint)
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.datastore.preferences)
    implementation(libs.graphics.path)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.play.services)
    implementation(libs.mlkit.text)
    implementation(libs.androidx.tracing)

    // LeakCanary solo en debug y solo si se pide (-Pleakcanary): cuando encuentra algo vuelca la memoria y la app
    // se congela unos segundos, y el debug es el que se usa manejando. Ver docs/performance.md.
    if (providers.gradleProperty("leakcanary").isPresent) debugImplementation(libs.leakcanary.android)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
