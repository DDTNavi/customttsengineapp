import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinAndroid)
}

// Every build here is a debug build for testing, signed with a throwaway key from
// keystore.properties (see README). A release APK is made and signed elsewhere, by the owner.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "hu.ddt.navi.voice"
    compileSdk = 34

    defaultConfig {
        applicationId = "hu.ddt.navi.voice"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
        // The one ABI the DDT Navi tablet and phones use. The Sherpa AAR carries four.
        ndk { abiFilters += "arm64-v8a" }
        // Where the voice models are fetched from at run time (never bundled in the APK).
        buildConfigField("String", "MODELS_URL", "\"https://ddtnavi.nux.hu/v1/voice-models\"")
    }

    signingConfigs {
        if (keystoreProps.getProperty("storeFile") != null) {
            create("throwaway") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("throwaway")?.let { signingConfig = it }
        }
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    packaging { jniLibs { useLegacyPackaging = false } }
}

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.sherpa.onnx)
    testImplementation(libs.junit)
    // The Android jar only stubs org.json; JVM tests need the real one.
    testImplementation(libs.org.json)
}
