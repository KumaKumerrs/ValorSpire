plugins {
    id("com.android.application")
}

android {
    namespace = "com.valorspire.sanguineblight"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.valorspire.sanguineblight"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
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
}

dependencies {
    // Pure Android framework + Canvas + AudioTrack for zero-bloat 60fps performance
}
