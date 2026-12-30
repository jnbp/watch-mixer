plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.jnbp.watchmixer.wear"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // The same id as the phone app: only then do the two find each other.
        applicationId = "io.github.jnbp.watchmixer"
        minSdk = 36
        targetSdk = 36
        versionCode = 1_000_008
        versionName = "0.2.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    buildTypes {
        release {
            // Leaves out all the parts of the libraries that nothing uses, which is most of them.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Releases are signed by their workflow. This is for trying out a small build on an emulator.
            if (providers.gradleProperty("tryOut").isPresent) signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.wear.compose.material3)
    implementation(libs.androidx.wear.compose.foundation)
    implementation(libs.androidx.wear.complications.data.source.ktx)
    implementation(libs.androidx.wear.watchfacepush)
    implementation(libs.androidx.wear.remote.interactions)
    implementation(libs.androidx.wear.tiles)
    implementation(libs.androidx.wear.protolayout)
    implementation(libs.androidx.concurrent.futures)
    implementation(libs.guava.listenablefuture)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.wearable)
}
