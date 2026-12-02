import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Optional: put screenporch.lat / screenporch.lon in local.properties (gitignored) so the
// sky follows your exact sunrise/sunset. Otherwise longitude is estimated from the TV's timezone.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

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
        unitTests.isReturnDefaultValues = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }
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
    testImplementation("junit:junit:4.13.2")
}
