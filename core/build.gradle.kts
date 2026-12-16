import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.allopen)
    alias(libs.plugins.kotlinx.benchmark)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// Benchmark del parser y las reglas (JMH vía kotlinx-benchmark) sobre el corpus OCR de los tests.
// ./gradlew :core:benchmark (medición completa) o :core:ciBenchmark (corta, la que corre en CI).
val benchmarkSourceSet = sourceSets.create("benchmark") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
    resources.srcDir("src/test/resources")
}
configurations.named("benchmarkImplementation") { extendsFrom(configurations.implementation.get()) }

allOpen { annotation("org.openjdk.jmh.annotations.State") }

benchmark {
    targets { register(benchmarkSourceSet.name) }
    configurations {
        named("main") {
            warmups = 5
            iterations = 10
            iterationTime = 1
            iterationTimeUnit = "s"
        }
        register("ci") {
            warmups = 2
            iterations = 3
            iterationTime = 1
            iterationTimeUnit = "s"
        }
    }
}

dependencies {
    "benchmarkImplementation"(libs.kotlinx.benchmark.runtime)
    implementation(libs.serialization.json)
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    systemProperty("fixtures.dir", rootProject.file("fixtures").absolutePath)
}
