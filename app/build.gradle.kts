plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.anonymouschat.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.anonymouschat.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // ── Compose BOM ──────────────────────────────────────────────
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // ── Navegación Compose ────────────────────────────────────────
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // ── Animaciones ───────────────────────────────────────────────
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.animation:animation-core")

    // ── Tests ─────────────────────────────────────────────────────
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // DataStore — guardar tokens
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")

    // Corrutinas
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Librería oficial de Google para almacenamiento encriptado
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    implementation("androidx.core:core-splashscreen:1.0.1")

    // websocket
    implementation("org.hildan.krossbow:krossbow-stomp-core:7.1.0")
    implementation("org.hildan.krossbow:krossbow-websocket-okhttp:7.1.0")

    //icons
    implementation("androidx.compose.material:material-icons-extended:1.6.8")

    implementation("com.password4j:password4j:1.8.2")

    implementation("androidx.biometric:biometric:1.1.0")

    // ── Room (base de datos local: contactos, claves X3DH, sesiones) ──
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // ── Curve25519 (Diffie-Hellman para X3DH / Double Ratchet) ───────
    // Librería oficial de Signal. AAR backed por código nativo cuando
    // está disponible (Curve25519.BEST), cae a Java puro si no -- así
    // funciona en cualquier dispositivo sin depender de un .so específico.
    implementation("org.whispersystems:curve25519-android:0.5.0")


    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // ── QR Code generation (mostrar el QR propio) ──────────────
    implementation("com.google.zxing:core:3.5.3")

// ── QR Code scanning (escanear el QR de otro) ─────────────
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

// ── Permisos de cámara en Compose ─────────────────────────
    implementation("com.google.accompanist:accompanist-permissions:0.37.3")

    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
}