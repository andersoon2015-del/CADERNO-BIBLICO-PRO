import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.nexusplay.tv"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.nexusplay.tv"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "0.2.0-beta.1"

    }
    buildTypes {
        getByName("debug") {
            val url = providers.gradleProperty("nexusApiBaseUrl").orElse("http://10.0.2.2:4000").get()
            buildConfigField("String", "API_BASE_URL", "\"${url}\"")
        }
        getByName("release") {
            val url = providers.gradleProperty("nexusReleaseApiBaseUrl").orNull
            val buildingRelease = gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }
            if (buildingRelease) {
                require(!url.isNullOrBlank()) { "Informe -PnexusReleaseApiBaseUrl=https://seu-dominio para gerar release." }
                val parsed = runCatching { URI(url) }.getOrNull()
                require(parsed?.scheme.equals("https", ignoreCase = true) &&
                    !parsed?.host.isNullOrBlank() && parsed?.host != "localhost" &&
                    parsed?.host != "127.0.0.1" && parsed?.host != "10.0.2.2" &&
                    parsed?.host?.endsWith(".local") != true) { "Release exige API HTTPS pública." }
            }
            buildConfigField("String", "API_BASE_URL", "\"${url ?: "https://invalid.example"}\"")
            isMinifyEnabled = false
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.tv:tv-material:1.0.0")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
