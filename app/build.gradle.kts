plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The signing key is never part of the repository, see README.
val keystore = System.getenv("KEYSTORE_FILE")

android {
    namespace = "io.github.ps_elektronik.duracalc"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.ps_elektronik.duracalc"
        minSdk = 29
        targetSdk = 35
        versionCode = 3
        versionName = "0.0.3"
    }

    signingConfigs {
        // Public key for test builds only, so they can be updated without uninstalling.
        getByName("debug") {
            storeFile = file("test-key.p12")
            storePassword = "android"
            keyAlias = "test"
            keyPassword = "android"
        }
        if (keystore != null) create("release") {
            storeFile = file(keystore)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "duracalc"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        debug {
            // Test builds can be installed next to the released app.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-test"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.10.1")

    testImplementation("junit:junit:4.13.2")
}
