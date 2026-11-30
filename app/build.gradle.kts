plugins {
    id("com.android.application") version "9.1.1"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10"
}

android {
    namespace = "com.local.notedesk.android"
    compileSdk { version = release(37) }
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.local.notedesk.android"
        minSdk = 26
        targetSdk = 37
        versionCode = 37
        versionName = "0.13.8"
        resValue("string", "app_version", requireNotNull(versionName))
    }

    buildFeatures {
        compose = true
        resValues = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
}

val updateVersion = requireNotNull(android.defaultConfig.versionName)
require(updateVersion.matches(Regex("""[0-9]+\.[0-9]+(?:\.[0-9]+)?"""))) {
    "Use duas partes para versões oficiais ou três para versões de teste."
}
val distributionFolder = if (updateVersion.count { it == '.' } == 2) "Beta-teste" else "Estável-oficial"

tasks.register<Copy>("packageUpdate") {
    dependsOn("assembleDebug")
    from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
    into(layout.projectDirectory.dir("../$distributionFolder"))
    rename { "Vibrancy-$updateVersion.apk" }
}
