// The template watch face: resources only, no code. The phone app carries the built APK as an
// asset, swaps res/raw/watchface.xml for the design made on the phone and signs the result.
plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.jnbp.watchmixer.watchfacepush.mixer"
    compileSdk {
        version = release(37)
    }
    enableKotlin = false

    defaultConfig {
        // Watch Face Push only accepts "<phone app id>.watchfacepush.<name>".
        applicationId = "io.github.jnbp.watchmixer.watchfacepush.mixer"
        minSdk = 36
        targetSdk = 36
        versionCode = 4
        versionName = "0.2.1"
    }

    // The fonts: the app draws its previews with the same files the watch gets.
    sourceSets {
        getByName("main") {
            res.srcDir("../shared/res")
        }
    }

    buildTypes {
        // Minifying strips the empty dex files, which a watch face must not contain.
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = false
        }
    }
}
