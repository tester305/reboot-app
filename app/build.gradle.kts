android {
    namespace = "com.ornek.rebootapp"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ornek.rebootapp"
        minSdk = 16
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildFeatures {
        compose = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
}

dependencies {
    // No Compose or AndroidX dependencies required
}
