import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localPropertiesFile = rootProject.file("local.properties")
val localProperties = Properties().apply {
    if (localPropertiesFile.isFile) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

fun requiredApiKey(propertyName: String): String {
    val value = localProperties.getProperty(propertyName)
        ?: throw GradleException("Missing $propertyName in local.properties. See README.md.")
    if (!value.matches(Regex("^AIza[0-9A-Za-z_-]{30,}$"))) {
        throw GradleException("$propertyName in local.properties is not a valid API-key value.")
    }
    return value
}

fun requiredRequestKey(): String {
    val value = localProperties.getProperty("MELO_PO_TOKEN_REQUEST_KEY")
        ?: throw GradleException("Missing MELO_PO_TOKEN_REQUEST_KEY in local.properties. See README.md.")
    if (!value.matches(Regex("^[A-Za-z0-9_-]{16,}$"))) {
        throw GradleException("MELO_PO_TOKEN_REQUEST_KEY in local.properties has an invalid format.")
    }
    return value
}

android {
    namespace = "com.hiro.melomelo"
    compileSdk = 35

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "com.hiro.melomelo"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.2"
        buildConfigField("String", "YOUTUBE_API_KEY", "\"${requiredApiKey("MELO_YOUTUBE_API_KEY")}\"")
        buildConfigField("String", "YOUTUBE_PO_TOKEN_API_KEY", "\"${requiredApiKey("MELO_YOUTUBE_PO_TOKEN_API_KEY")}\"")
        buildConfigField("String", "YOUTUBE_VR_IOS_API_KEY", "\"${requiredApiKey("MELO_YOUTUBE_VR_IOS_API_KEY")}\"")
        buildConfigField("String", "YOUTUBE_VR_QUEST_API_KEY", "\"${requiredApiKey("MELO_YOUTUBE_VR_QUEST_API_KEY")}\"")
        buildConfigField("String", "YOUTUBE_PO_TOKEN_REQUEST_KEY", "\"${requiredRequestKey()}\"")
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }

    buildTypes {
        release {
            // Debug-signed so minified builds can be installed directly for
            // on-device perf testing; replace with a real keystore for store.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    testOptions.unitTests.isIncludeAndroidResources = true

    buildFeatures {
        compose = true
        buildConfig = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    // YouTube stream extraction failsafe (signature/n deciphering), as in BitChord.
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.27.1")
    implementation("androidx.media3:media3-session:1.5.1")
    // Exposes the media1 compat MediaStyle classes our custom notification
    // provider uses (Media3 brings it transitively at runtime only).
    implementation("androidx.media:media:1.7.0")
    // Ships the generated baseline profile (generate via a macrobenchmark
    // module on-device; see docs/performance.md).
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.google.android.gms:play-services-auth:21.3.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
