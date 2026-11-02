import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kover)
}

composeCompiler {
    stabilityConfigurationFile = rootProject.layout.projectDirectory.file("app/compose-stability.conf")
}

android {
    namespace = "com.signswipe.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.signswipe.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 24
        versionName = "1.16.6"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing: the key and its passwords stay OUTSIDE the repository. Put them in key.properties
    // (git-ignored) next to settings.gradle.kts: storeFile=, storePassword=, keyAlias=, keyPassword=.
    // Without that file the release build is simply left unsigned.
    val keyProps = rootProject.file("key.properties").takeIf { it.exists() }?.let { f ->
        Properties().apply { f.inputStream().use { load(it) } }
    }
    if (keyProps != null) {
        signingConfigs {
            create("release") {
                fun prop(name: String): String = requireNotNull(keyProps.getProperty(name)) { "key.properties: '$name' is missing" }
                storeFile = rootProject.file(prop("storeFile"))
                storePassword = prop("storePassword")
                keyAlias = prop("keyAlias")
                keyPassword = prop("keyPassword")
            }
        }
    }

    // v1.5: ML Kit OCR ships a native library per CPU type (~11MB each). One APK per phone type keeps the phone
    // download small; compressed .so files shrink it further (unpacked once at install).
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }
    packaging { jniLibs { useLegacyPackaging = true } }

    buildTypes {
        debug {
            // LR-09: en-XA / ar-XB pseudo-locales to catch truncation with longer text.
            isPseudoLocalesEnabled = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keyProps != null) signingConfig = signingConfigs.getByName("release")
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
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                test.systemProperty("robolectric.logging", "stdout")
                test.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                test.systemProperty("shots.dir", rootProject.file("build/shots").absolutePath)
                // Optional mirror for environments where Maven Central is rate-limited.
                providers.gradleProperty("robolectricRepoUrl").orNull?.let {
                    test.systemProperty("robolectric.dependency.repo.url", it)
                }
            }
        }
    }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/contentAssets"))
    androidResources { noCompress += listOf("mp3", "webp") }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

/** Copies the single-source content (repo root) into app assets. See DESIGN.md §5.1. */
val copyContent by tasks.registering(Sync::class) {
    from(rootProject.file("content")) {
        include("signs.json", "hangul_chart.json", "locales.json", "courses.json", "age_profiles.json", "seasons.json")
        into("content")
    }
    from(rootProject.file("assets/signs")) { into("signs") }
    from(rootProject.file("voice_cache/gemini")) {
        exclude("manifest.js")
        into("voice/gemini")
    }
    from(rootProject.file("voice_cache/typecast")) {
        exclude("manifest.js")
        into("voice/typecast")
    }
    into(layout.buildDirectory.dir("generated/contentAssets"))
}
tasks.named("preBuild") { dependsOn(copyContent) }

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.ui.tooling.preview)
    // v1.5 FR-140: camera + on-device Korean OCR (bundled model — works offline, no INTERNET needed)
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.mlkit.text.korean)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(testFixtures(project(":core")))
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.androidx.navigation.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
}

// Compose UI tests need ComponentActivity from the debug-only ui-test-manifest, so they cannot run
// against the release variant. Unit tests run on debug; release is checked by assembleRelease (R8).
tasks.configureEach { if (name == "testReleaseUnitTest") enabled = false }
