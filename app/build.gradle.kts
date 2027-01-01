plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

// Version = digits of the CI run number: (N / 100).(tens).(ones).
val run = System.getenv("BUILD_NUMBER")?.toIntOrNull() ?: 1
val keystore: String? = System.getenv("KEYSTORE_FILE")?.takeIf { it.isNotEmpty() }

android {
    namespace = "io.github.gc3.myourai"
    // Compose 1.13 needs 37.1 or later.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "io.github.gc3.myourai"
        minSdk = 29
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = run
        versionName = "${run / 100}.${run / 10 % 10}.${run % 10}"

        // Both phone processors, and the one of the CI emulator so that the tested APK is the released one.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storeType = "PKCS12"
                storePassword = System.getenv("SIGNING_PASSWORD")
                keyAlias = "myourai"
                keyPassword = System.getenv("SIGNING_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Without the key the build is only for the CI launch test and is never released.
            signingConfig = signingConfigs.getByName(if (keystore != null) "release" else "debug")
        }
    }

    flavorDimensions += "channel"
    productFlavors {
        create("sideload") { dimension = "channel" }
        create("play") { dimension = "channel" }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.room3.runtime)
    implementation(libs.sqlcipher)
    ksp(libs.room3.compiler)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}
