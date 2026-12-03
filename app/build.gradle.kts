import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

// Optional: put screenporch.lat / screenporch.lon in local.properties (gitignored) so the
// sky follows your exact sunrise/sunset. Otherwise longitude is estimated from the TV's timezone.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

// Both apps must share a release certificate. Credentials stay outside version control.
val releaseSigning = Properties().apply {
    rootProject.file("release-signing.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun signingValue(key: String): String? = providers.environmentVariable("SCREENPORCH_" + key.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase()).orNull
    ?: releaseSigning.getProperty(key)
val releaseKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
val signingReady = releaseKeys.all { !signingValue(it).isNullOrBlank() }

android {
    namespace = "app.screenporch.tv"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.screenporch.tv"
        minSdk = 28
        targetSdk = 36
        versionCode = 2
        versionName = "0.9.0-beta"
        buildConfigField("double", "SKY_LAT", localProps.getProperty("screenporch.lat", "Double.NaN"))
        buildConfigField("double", "SKY_LON", localProps.getProperty("screenporch.lon", "Double.NaN"))
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    signingConfigs {
        if (signingReady) create("release") {
            storeFile = rootProject.file(signingValue("storeFile")!!)
            storePassword = signingValue("storePassword")
            keyAlias = signingValue("keyAlias")
            keyPassword = signingValue("keyPassword")
        }
    }

    buildTypes {
        debug {
            // Install beside the household's real app during device acceptance testing.
            if (providers.gradleProperty("acceptanceBuild").isPresent) {
                applicationIdSuffix = ".acceptance"
                versionNameSuffix = "-acceptance"
            }
        }
        release {
            isMinifyEnabled = false
            if (signingReady) signingConfig = signingConfigs.getByName("release")
        }
    }
}

roborazzi {
    outputDir.set(file("src/test/snapshots"))
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("com.google.zxing:core:3.5.3")
    testImplementation(composeBom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.78.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.78.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-junit-rule:1.78.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Never silently produce a distributable release signed with a development key (or unsigned).
tasks.matching { it.name == "packageRelease" || it.name == "packageReleaseBundle" }.configureEach {
    doFirst {
        check(signingReady) { "Release signing is missing. See release-signing.properties.example and docs/RELEASING.md." }
    }
}
