plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ao.isabelaugusto.sobreangola"
    compileSdk = 36

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        create("stableTest") {
            storeFile = file(System.getenv("ANDROID_KEYSTORE_PATH") ?: error("ANDROID_KEYSTORE_PATH não definido"))
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: error("ANDROID_KEYSTORE_PASSWORD não definido")
            keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: "sobre-angola"
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD") ?: error("ANDROID_KEY_PASSWORD não definido")
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("stableTest")
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("stableTest")
        }
    }

    defaultConfig {
        applicationId = "ao.isabelaugusto.sobreangola"
        minSdk = 24
        targetSdk = 36
        versionCode = 31
        versionName = "0.31.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("com.google.android.gms:play-services-ads:25.5.0")
    implementation("com.google.android.ump:user-messaging-platform:3.2.0")
}
