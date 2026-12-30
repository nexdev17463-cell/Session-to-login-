plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.chaquo.python")
}

android {
    namespace = "com.sessiongram"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.sessiongram"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

chaquopy {
    defaultConfig {
        version = "3.12"
        buildPython("python")
        pip {
            options("--no-deps")
            install("-r", "requirements.txt")
        }
    }
}

dependencies {
    implementation("androidx.activity:activity-ktx:1.10.1")
}
