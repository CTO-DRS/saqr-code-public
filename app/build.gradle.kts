import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// v0.1.89 offline licensing: Ed25519. The app carries only the PUBLIC key, which can verify
// tokens but never mint them, so it is safe in source and in every build. The private signing
// seed stays with the developer (vault / keystore.properties → licenseSigningKey, used by
// scripts/license_tool.py). `licensePublicKey` in keystore.properties may override it for tests.
val licensePublicKeyHex = (keystoreProps.getProperty("licensePublicKey")?.trim()
    ?: "d61ed75dc771abd45a8d822721049e642e23374c2142870a8c6ab5f86cb0b8ae").lowercase()
require(licensePublicKeyHex.matches(Regex("[0-9a-f]{64}"))) { "licensePublicKey must be 64 hex chars" }

android {
    namespace = "com.ctodrs.saqrcode"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.ctodrs.saqrcode"
        minSdk = 26
        targetSdk = 35
        versionCode = 151
        versionName = "0.2.12"
        ndk { abiFilters += "arm64-v8a" }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resourceConfigurations += listOf("en", "ar")
        buildConfigField("String", "SAQR_LICENSE_PUBKEY", "\"$licensePublicKeyHex\"")
    }

    signingConfigs {
        create("release") {
            if (keystoreProps.getProperty("storeFile") != null) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 shrinks unused library code; names stay readable (-dontobfuscate in proguard-rules.pro).
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }

    packaging {
        // proot & its loader must be real files on disk (nativeLibraryDir) so they can be exec'd.
        jniLibs { useLegacyPackaging = true }
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*",
                "META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "plugin.properties",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF", "about.html"
            )
        }
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = System.getenv("SAQR_TEST_HEAP") ?: "3g"
                // Fresh JVM every 40 classes: a long shared JVM leaves the main looper busy and Compose UI tests hit AppNotIdle.
                it.setForkEvery(40)
                // Robolectric fetches android-all jars at runtime; Maven Central rate-limits shared IPs, so use Google's mirror.
                it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
                // Screenshot rendering is opt-in: SAQR_SCREENS=1 ./gradlew testDebugUnitTest --tests '*ScreenshotTest*'
                it.systemProperty("saqr.screens", System.getenv("SAQR_SCREENS") ?: "0")
                it.systemProperty("saqr.screens.dir", rootProject.file("dist/screens").absolutePath)
                // v0.12: without SAQR_SCREENS=1 the screenshot class never runs at all — its compose
                // activity rule launches before the @Before gate could assume-skip it, which made the
                // whole suite fail on machines without Robolectric native graphics.
                if (System.getenv("SAQR_SCREENS") != "1") {
                    it.exclude("**/ScreenshotTest*")
                }
            }
        }
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

tasks.configureEach {
    if (name == "validateSigningRelease") {
        doFirst {
            val required = listOf(
                "storeFile" to keystoreProps.getProperty("storeFile"),
                "storePassword" to keystoreProps.getProperty("storePassword"),
                "keyAlias" to keystoreProps.getProperty("keyAlias"),
                "keyPassword" to keystoreProps.getProperty("keyPassword"),
            )
            val missing = required.filter { it.second.isNullOrBlank() }.map { it.first }
            if (missing.isNotEmpty()) {
                throw GradleException("Release signing is not configured; missing: ${missing.joinToString()}")
            }
            if (!rootProject.file(keystoreProps.getProperty("storeFile")!!).isFile) {
                throw GradleException("Release signing storeFile does not exist")
            }
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // v0.1.72: Shizuku status and permission (the privileged-execution service comes in a later phase).
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation("org.eclipse.jgit:org.eclipse.jgit:5.13.3.202401111512-r")
    implementation("org.slf4j:slf4j-nop:1.7.36")
    implementation("com.github.termux.termux-app:terminal-emulator:v0.118.1")
    // v0.11 Google Play Billing (PBL 8.x — v7 is no longer accepted by Play).
    // 8.0.0: last 8.x line compatible with this project's Kotlin 2.0 metadata reader.
    implementation("com.android.billingclient:billing-ktx:8.0.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test:core:1.6.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
