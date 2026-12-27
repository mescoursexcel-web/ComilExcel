plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Clé de signature stable (facultative) : fournie par des variables d'environnement
val keystorePath: String? = System.getenv("VT_KEYSTORE_PATH")

android {
    namespace = "com.verroutactile"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.verroutactile"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "2.0"
    }

    signingConfigs {
        if (keystorePath != null) {
            create("publication") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("VT_KEYSTORE_PASSWORD")
                keyAlias = "verroutactile"
                keyPassword = System.getenv("VT_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("publication") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    testImplementation("junit:junit:4.13.2")
}
