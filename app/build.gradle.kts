import com.android.build.api.attributes.BuildTypeAttr
import org.gradle.api.attributes.Attribute

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.jnbp.watchmixer"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.jnbp.watchmixer"
        minSdk = 31
        targetSdk = 37
        versionCode = 8
        versionName = "0.2.1"
    }

    // The fonts: the app draws its previews with the same files the watch gets.
    sourceSets {
        getByName("main") {
            res.srcDir("../shared/res")
        }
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
    packaging {
        resources {
            // docs.zip looks like leftovers, but holds the rules the validator reads.
            excludes += setOf("NOTICE", "META-INF/versions/9/module-info.class", "META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/versions/9/OSGI-INF/MANIFEST.MF")
        }
    }
}

// The built template watch face, always its release variant.
val watchFaceTemplate = configurations.create("watchFaceTemplate") {
    isCanBeResolved = true
    isCanBeConsumed = false
    isTransitive = false
    attributes {
        attribute(Attribute.of(BuildTypeAttr::class.java), objects.named(BuildTypeAttr::class.java, "release"))
        attribute(Attribute.of("artifactType", String::class.java), "apk")
    }
}

dependencies {
    "watchFaceTemplate"(project(":watchface"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.wearable)
    implementation(libs.androidx.wear.remote.interactions)
    implementation(libs.guava)
    implementation(libs.zxing.core)
    implementation(libs.play.services.code.scanner)
    implementation(libs.apksig)
    implementation(libs.validator.push.android)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}

/** Copies the template into the assets as watchface-template.apk. */
abstract class CopyTemplateTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apkFolder: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val assets: DirectoryProperty

    @TaskAction
    fun copy() {
        val apk = apkFolder.asFileTree.files.single { it.extension == "apk" }
        apk.copyTo(assets.get().file("watchface-template.apk").asFile, overwrite = true)
    }
}

androidComponents.onVariants { variant ->
    val name = variant.name.replaceFirstChar { it.uppercase() }
    val copyTemplate = tasks.register<CopyTemplateTask>("copyWatchFaceTemplate$name") {
        apkFolder.from(watchFaceTemplate)
    }
    variant.sources.assets!!.addGeneratedSourceDirectory(copyTemplate) { it.assets }
}
