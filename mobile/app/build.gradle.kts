import com.android.build.api.variant.BuildConfigField
import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.paparazzi)
}

val signaLocalProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val signaRevision = providers.exec {
    workingDir(rootProject.projectDir)
    commandLine("git", "rev-parse", "--short=12", "HEAD")
}.standardOutput.asText.map { it.trim() }
val signaDirty = providers.exec {
    workingDir(rootProject.projectDir)
    commandLine("git", "status", "--porcelain")
}.standardOutput.asText.map { it.isNotBlank() }
val explicitApiBaseUrl = providers.gradleProperty("signa.apiBaseUrl")
    .orElse(providers.environmentVariable("SIGNA_API_BASE_URL"))
val signaApiBaseUrl = explicitApiBaseUrl
    .getOrElse(signaLocalProperties.getProperty("API_BASE_URL", "http://10.0.2.2:8080/api/v1/"))
// Chỉ dùng để cài release trên thiết bị của nhóm, không dùng để phát hành.
val signaLocalRelease = providers.gradleProperty("signa.localRelease").map(String::toBoolean).getOrElse(false)
val releaseApiBaseUrl = explicitApiBaseUrl.orElse("").map { value ->
    val url = runCatching { URI(value) }.getOrNull()
    require(url != null && url.scheme.equals("https", ignoreCase = true) &&
        url.host != null && url.rawUserInfo == null && url.rawFragment == null && url.rawQuery == null) {
        "Bản release yêu cầu URL API HTTPS qua -Psigna.apiBaseUrl hoặc SIGNA_API_BASE_URL."
    }
    BuildConfigField("String", "\"$value\"", "URL API HTTPS của bản release")
}
val signaVietMapKey = providers.environmentVariable("VIETMAP_API_KEY")
    .getOrElse(signaLocalProperties.getProperty("VIETMAP_API_KEY", "")).trim()

val signaVietMapSearchKey = providers.environmentVariable("VIETMAP_SEARCH_API_KEY")
    .getOrElse(signaLocalProperties.getProperty("VIETMAP_SEARCH_API_KEY", "")).trim().ifBlank { signaVietMapKey }
val signaVietMapRouteKey = providers.environmentVariable("VIETMAP_ROUTE_API_KEY")
    .getOrElse(signaLocalProperties.getProperty("VIETMAP_ROUTE_API_KEY", "")).trim().ifBlank { signaVietMapSearchKey }

android {
    namespace = "com.signa.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        buildConfigField("String", "SOURCE_REVISION", "\"${signaRevision.get()}${if (signaDirty.get()) "+dirty" else ""}\"")
        buildConfigField("String", "VIETMAP_API_KEY", "\"${signaVietMapKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "VIETMAP_SEARCH_API_KEY", "\"${signaVietMapSearchKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "VIETMAP_ROUTE_API_KEY", "\"${signaVietMapRouteKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "API_BASE_URL", "\"${signaApiBaseUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        manifestPlaceholders["usesCleartextTraffic"] = "false"
        applicationId = "com.signa.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["usesCleartextTraffic"] = "true"
        }
        create("standard") {
            initWith(getByName("debug"))
            applicationIdSuffix = null
            isDebuggable = false
            matchingFallbacks += listOf("debug")
        }
        release {
            applicationIdSuffix = ".release"
            if (signaLocalRelease) {
                signingConfig = signingConfigs.getByName("debug")
                manifestPlaceholders["usesCleartextTraffic"] = signaApiBaseUrl.startsWith("http://").toString()
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    androidResources.noCompress += "tflite"
    sourceSets.getByName("androidTest").assets.directories.addAll(
        listOf("$projectDir/schemas", "$projectDir/src/test/resources/vision")
    )
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        if (!signaLocalRelease) checkNotNull(variant.buildConfigFields).put("API_BASE_URL", releaseApiBaseUrl)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.litert)
    implementation(libs.litert.gpu)
    implementation(libs.litert.gpu.api)
    implementation(libs.vietmap.sdk)
    implementation(libs.vietmap.geojson)
    implementation(libs.vietmap.turf)
    // VietMap (libmapbox-gl) nạp com.google.gson khi khởi động phần native; thiếu là crash.
    implementation(libs.gson)
    implementation(libs.play.services.location)
    implementation(libs.kotlinx.coroutines.play.services)
    androidTestImplementation(libs.androidx.room.testing)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.retrofit)
    implementation(libs.retrofit.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.okhttp.mockwebserver)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.datastore.preferences)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    debugImplementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.activity.compose)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.work.runtime)
}
