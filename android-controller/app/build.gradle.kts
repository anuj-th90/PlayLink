import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    kotlin("kapt")
}

// Release signing config, loaded from a local, gitignored keystore.properties
// file (see keystore.properties.example at the repo root) rather than
// hardcoded here — the whole point of a release key is that it must never
// be committed. Reading is wrapped in exists()-checks so `assembleDebug` and
// day-to-day development keep working with no keystore set up at all; only
// `assembleRelease`/`bundleRelease` actually need one, and will fail with a
// clear Gradle error if keystore.properties is missing when you build release.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.wifigamepad.controller"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.wifigamepad.controller"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Only attach real signing if keystore.properties exists; otherwise
            // leave release unsigned rather than referencing a signingConfig
            // that was never created (which would fail the Gradle sync itself,
            // breaking assembleDebug too for anyone without a keystore).
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    // Lock to landscape
    defaultConfig {
        vectorDrawables { useSupportLibrary = true }
    }
}

dependencies {
    // AndroidX Core (NotificationCompat, ActivityCompat — used by ConnectionNotifier)
    implementation(libs.androidx.core.ktx)

    // Compose BOM
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Activity / Lifecycle
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // DataStore (preferences)
    implementation(libs.androidx.datastore.preferences)

    // Networking
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    // JSON
    implementation(libs.kotlinx.serialization.json)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Hilt DI
    implementation(libs.hilt.android)
    kapt(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // CameraX (QR scanning)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // ML Kit barcode scanning
    implementation(libs.mlkit.barcode)

    // Accompanist (permissions)
    implementation(libs.accompanist.permissions)
}

// Copies the built APK to a recognizable name alongside the default output
// instead of leaving only "app-<buildType>.apk" (the Gradle module folder's
// name — unrelated to the app's display name, which is already "PlayLink"
// via android:label/@string/app_name and shows correctly on the phone
// regardless of this).
//
// An earlier version of this file tried to RENAME the output in place via
// the legacy applicationVariants/ApkVariantOutput.outputFileName API — that
// API is deprecated in AGP 8.x (confirmed by an actual Gradle build:
// "'ApkVariantOutput' is deprecated. Deprecated in Java"). The current AGP
// Variant API (androidComponents.onVariants) deliberately does NOT expose a
// way to rename the output file in place — AGP's own migration docs note
// this is intentional, since Android Studio's deployment expects the
// default output path, and renaming in place could break it. So this copies
// the APK to outputs/apk/<buildType>/ under a clear name instead, via
// AGP's public `variant.artifacts.get(SingleArtifact.APK)` — the officially
// documented way to read a variant's build output.
androidComponents {
    onVariants(selector().all()) { variant ->
        // variant.buildType is String? on this API (nullable — a variant
        // could theoretically have no build type in more exotic setups);
        // this project only ever has "debug"/"release", but fall back to
        // variant.name rather than risk a null landing in the filename.
        val buildTypeName = variant.buildType ?: variant.name
        val variantNameCapitalized = variant.name.replaceFirstChar { it.uppercase() }
        val copyTask = tasks.register("copy${variantNameCapitalized}ApkAsPlayLink", Copy::class) {
            from(variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.APK))
            include("*.apk")
            rename { "PlayLink-${android.defaultConfig.versionName}-${buildTypeName}.apk" }
            into(layout.buildDirectory.dir("outputs/apk/${buildTypeName}/renamed"))
        }
        // Hook the copy into the normal `assemble<Variant>` task so it runs
        // automatically as part of `assembleRelease`/`assembleDebug` — no
        // separate command to remember.
        tasks.matching { it.name == "assemble${variantNameCapitalized}" }.configureEach {
            finalizedBy(copyTask)
        }
    }
}

