plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "ne.quranwarsh"
    compileSdk = 35

    defaultConfig {
        applicationId = "ne.quranwarsh"
        minSdk = 29          // Android 10 et plus
        targetSdk = 35
        versionCode = 4
        versionName = "4.0.0"
    }

    // Clé de signature fixe fournie par les secrets GitHub (la même que CompilExcel) :
    // chaque nouvelle version s'installe ainsi par-dessus la précédente.
    val keystorePath = System.getenv("CX_KEYSTORE_PATH")
    signingConfigs {
        if (keystorePath != null) create("fixe") {
            storeFile = file(keystorePath)
            storePassword = System.getenv("CX_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("CX_KEY_ALIAS") ?: "compilexcel"
            keyPassword = System.getenv("CX_KEYSTORE_PASSWORD")
        }
    }
    val signing = if (keystorePath != null) signingConfigs.getByName("fixe") else signingConfigs.getByName("debug")

    buildTypes {
        debug { signingConfig = signing }
        release {
            signingConfig = signing
            // R8 : retire le code inutilisé (icônes, bibliothèques) pour un APK beaucoup plus léger.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
    buildFeatures { compose = true }
    androidResources {
        // La base du Coran est copiée telle quelle (pas de compression) pour une ouverture rapide.
        noCompress += "db"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // Audio : lecteur, lecture en arrière-plan, commandes de l'écran de verrouillage
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
    implementation("com.google.guava:guava:33.3.1-android")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
