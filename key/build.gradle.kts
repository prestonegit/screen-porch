plugins {
    id("com.android.application")
}

// Screen Porch Household Key: a paid app on Google Play whose only job is to prove the purchase.
// Screen Porch checks it's installed and signed with the same key, then unlocks household features.
// It has no permissions and no code that does anything else, so Screen Porch itself never needs
// Google's in-app billing library (which brings internet access and Google's own diagnostics).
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

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}
