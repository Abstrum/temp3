plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.nethelper.dnsguard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.nethelper.dnsguard"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        val totp = (System.getenv("TOTP_SECRET") ?: "").filter { it.isLetterOrDigit() }
        buildConfigField("String", "TOTP_SECRET", "\"" + totp + "\"")
    }
    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
