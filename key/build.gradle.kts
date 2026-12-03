import java.util.Properties

plugins {
    id("com.android.application")
}

// Screen Porch Household Key: a paid app on Google Play whose only job is to prove the purchase.
// Screen Porch checks it's installed and signed with the same key, then unlocks household features.
// It has no permissions and no code that does anything else, so Screen Porch itself never needs
// Google's in-app billing library (which brings internet access and Google's own diagnostics).
// Both apps must share a release certificate. Credentials stay outside version control.
val releaseSigning = Properties().apply {
    rootProject.file("release-signing.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun signingValue(key: String): String? = providers.environmentVariable("SCREENPORCH_" + key.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase()).orNull
    ?: releaseSigning.getProperty(key)
val releaseKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
val signingReady = releaseKeys.all { !signingValue(it).isNullOrBlank() }

android {
    namespace = "app.screenporch.tv.key"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.screenporch.tv.key"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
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
        release {
            isMinifyEnabled = false
            if (signingReady) signingConfig = signingConfigs.getByName("release")
        }
    }
}

// Never silently produce a distributable release signed with a development key (or unsigned).
tasks.matching { it.name == "packageRelease" || it.name == "packageReleaseBundle" }.configureEach {
    doFirst {
        check(signingReady) { "Release signing is missing. See release-signing.properties.example and docs/RELEASING.md." }
    }
}
