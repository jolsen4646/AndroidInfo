plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The app's version, as major.minor.patch. This is the only place to change it; see "Versions and releases" in README.md.
val appVersion = "1.0.0"

android {
    namespace = "com.example.androidinfo"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.androidinfo"
        minSdk = 23
        targetSdk = 37
        // 1.2.3 becomes 10203, so that it always rises with the version; minor and patch go up to 99.
        versionCode = appVersion.split(".").map(String::toInt).let { (major, minor, patch) ->
            require(minor in 0..99 && patch in 0..99) { "Minor and patch must be 0 to 99: $appVersion" }
            major * 10_000 + minor * 100 + patch
        }
        versionName = appVersion
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true // For the version under the title.
        compose = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.biometric)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
}
