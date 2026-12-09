plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "ne.compilexcel"
    compileSdk = 35

    defaultConfig {
        applicationId = "ne.compilexcel"
        minSdk = 26
        targetSdk = 35
        versionCode = 17
        versionName = "1.10.0"
    }

    // Clé de signature fixe, fournie par les secrets GitHub (jamais dans le dépôt) :
    // chaque nouvelle version s'installe ainsi par-dessus la précédente.
    val keystorePath = System.getenv("CX_KEYSTORE_PATH")
    signingConfigs {
        if (keystorePath != null) create("compilexcel") {
            storeFile = file(keystorePath)
            storePassword = System.getenv("CX_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("CX_KEY_ALIAS") ?: "compilexcel"
            keyPassword = System.getenv("CX_KEYSTORE_PASSWORD")
        }
    }
    val signing = if (keystorePath != null) signingConfigs.getByName("compilexcel") else signingConfigs.getByName("debug")

    buildTypes {
        debug {
            signingConfig = signing
        }
        release {
            signingConfig = signing
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging {
        resources.excludes += setOf(
            "META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*",
            "META-INF/versions/9/module-info.class", "META-INF/*.kotlin_module",
        )
    }
}


dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Lecture des anciens fichiers .xls (format BIFF). Les .xlsx et .csv sont lus par le moteur interne.
    implementation("org.apache.poi:poi:5.2.5")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
