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
        versionCode = 4
        versionName = "0.1.3"
        // Em produção, substitua pela URL HTTPS pública da API.
        val apiBase = providers.gradleProperty("nexusApiBaseUrl").orElse("http://10.0.2.2:4000").get()
        require(apiBase == "http://10.0.2.2:4000" || (apiBase.startsWith("https://") && !apiBase.contains("@"))) {
            "Para celulares e TV Boxes, configure uma API HTTPS sem credenciais na URL"
        }
        buildConfigField("String", "API_BASE_URL", "\"${apiBase}\"")
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.tv:tv-material:1.0.0")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
}

// Uma compilação release não pode usar o endpoint do emulador ou HTTP.
// A validação ocorre durante preReleaseBuild, sem impedir assembleDebug local.
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    doFirst {
        val configuredApi = providers.gradleProperty("nexusApiBaseUrl").orNull
        val parsedApi = runCatching { URI(configuredApi ?: "") }.getOrNull()
        require(
            parsedApi != null &&
            parsedApi.scheme.equals("https", ignoreCase = true) &&
            !parsedApi.host.isNullOrBlank() &&
            parsedApi.userInfo == null &&
            parsedApi.rawFragment == null &&
            parsedApi.rawQuery == null
        ) {
            "Release requer -PnexusApiBaseUrl=https://seu-dominio/api (sem credenciais, query ou fragmento)"
        }
    }
}
