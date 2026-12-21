plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.alterego.devicecontrol"
    compileSdk = 35

    defaultConfig {
        minSdk = 26 // AccessibilityNodeInfo.ACTION_SET_TEXT nécessite API 21+ ; 26 choisi comme
                    // plancher raisonnable pour le reste de l'écosystème Jetpack actuel.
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
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Mémoire SQLite.
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Clé API stockée chiffrée (Android Keystore) plutôt qu'en clair dans SharedPreferences.
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Client HTTP pour l'API du modèle choisi.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
