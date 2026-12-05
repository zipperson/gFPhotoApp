import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Reads `name=value` from a simple properties file, or null. Hand-parsed because
// java.util.Properties doesn't resolve reliably in this Gradle Kotlin DSL setup.
fun readProp(file: java.io.File, name: String): String? {
    if (!file.exists()) return null
    return file.readLines()
        .firstOrNull { it.trimStart().startsWith("$name=") || it.trimStart().startsWith("$name =") }
        ?.substringAfter("=")
        ?.trim()
}

// Release signing comes from a gitignored keystore.properties at the repo root
// (storeFile, storePassword, keyAlias, keyPassword). Absent file -> the release
// build is simply unsigned, so nothing here can leak a secret into git.
val keystoreProps = rootProject.file("keystore.properties")

android {
    // The Kotlin package stays com.frame.app; only the installed app id changes.
    namespace = "com.frame.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.syot"
        minSdk = 26
        // Google Play requires new apps and updates to target API 36 or higher.
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (keystoreProps.exists()) {
            create("release") {
                storeFile = rootProject.file(readProp(keystoreProps, "storeFile") ?: "")
                storePassword = readProp(keystoreProps, "storePassword")
                keyAlias = readProp(keystoreProps, "keyAlias")
                keyPassword = readProp(keystoreProps, "keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystoreProps.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    // Two distributions of the same app, differing only in how tips work:
    //  - play:   Google Play Billing tip jar (Play forbids other payment methods).
    //            Ship with `bundlePlayRelease`.
    //  - github: direct-download APK; tips by bank-transfer QR code, no billing
    //            library. Ship with `assembleGithubRelease`.
    flavorDimensions += "store"
    productFlavors {
        create("play") {
            dimension = "store"
        }
        create("github") {
            dimension = "store"
        }
    }

    // Direct-download APKs (GitHub Releases): one per phone CPU type, so a download
    // doesn't carry ML Kit's native libraries four times over (~124 MB -> ~40 MB).
    // Only when assembling a release APK; debug builds stay universal (emulators
    // work), and the Play bundle is split by Google Play itself.
    splits {
        abi {
            isEnable = gradle.startParameter.taskNames.any {
                it.contains("assemble", ignoreCase = true) && it.contains("Release", ignoreCase = true)
            }
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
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

    packaging {
        resources {
            // Several test/library jars ship their own copies of these metadata
            // files; the packager can't merge duplicates, so we drop them.
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/DEPENDENCIES",
                "/META-INF/*.kotlin_module",
                "META-INF/LICENSE.md",
                "META-INF/LICENSE-notice.md",
            )
        }
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Core / lifecycle
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    // Compose (BOM-managed versions)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // CameraX
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // ML Kit Pose Detection (wired in Phase 3; declared now for the seam)
    implementation(libs.mlkit.pose.detection)

    // ML Kit Face Detection (group mode: finds every face in the frame)
    implementation(libs.mlkit.face.detection)

    // DataStore (overlay/mode preferences)
    implementation(libs.androidx.datastore.preferences)

    // Permissions
    implementation(libs.accompanist.permissions)

    // Image loading (gallery thumbnails)
    implementation(libs.coil.compose)

    // Google Play Billing: the optional tip jar (one-time, consumable tips).
    // Play flavor only; the GitHub build uses a bank-transfer QR code instead.
    "playImplementation"(libs.play.billing.ktx)

    // Unit testing
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)

    // Instrumented testing
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.mockk.android) {
        // mockk-android drags in JUnit 5 (jupiter) transitively, which collides
        // on the androidTest classpath (our tests use JUnit 4). Keep it out.
        exclude(group = "org.junit.jupiter")
        exclude(group = "org.junit.platform")
    }
}
