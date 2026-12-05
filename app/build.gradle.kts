import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
    alias(libs.plugins.kotlin.serialization)
}

// Firebase is configured by google-services.json (download it from the Firebase
// console for the app id below and put it in this folder; it is gitignored).
// Without it the app still builds and runs, and the AI coach reports itself as
// unavailable, so you can work on everything else without a Firebase project.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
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

    // Room (scaffold only in Phase 1)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    kapt(libs.androidx.room.compiler)

    // DataStore (overlay/mode preferences)
    implementation(libs.androidx.datastore.preferences)

    // Permissions
    implementation(libs.accompanist.permissions)

    // Image loading (gallery thumbnails)
    implementation(libs.coil.compose)

    // JSON (reading the AI response)
    implementation(libs.kotlinx.serialization.json)

    // Firebase: anonymous sign-in, the credits/AI callable functions, and App
    // Check (Play Integrity) so only the real app can call them.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.functions)
    implementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)

    // Google Play Billing: the credit subscriptions
    implementation(libs.play.billing.ktx)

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
    androidTestImplementation(libs.androidx.room.testing)
}
