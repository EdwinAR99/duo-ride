import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Firma de release: se lee de keystore.properties (fuera del control de versiones).
// Ver docs/desarrollo.md, sección "Clave de firma".
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.interconn.moto"
    compileSdk = 36

    defaultConfig {
        // El código conserva el paquete original; esto es lo que identifica la app instalada.
        applicationId = "com.duoride.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 12
        versionName = "0.9.1"
        // Solo procesadores de teléfono. Para usar un emulador x86, añadir "x86_64".
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Convive en el teléfono con la app publicada, que lleva otra firma.
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
            if (keystoreProps.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    // Las librerías traen otros idiomas: sin esto, en un teléfono en francés se mezclarían con el inglés.
    androidResources { localeFilters += listOf("en", "es") }
    // El idioma se cambia dentro de la app: que un paquete para tiendas no los separe.
    bundle { language { enableSplit = false } }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.2")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // WebRTC precompilado (audio P2P)
    implementation("io.getstream:stream-webrtc-android:1.3.9")
    // Generación y escaneo de QR
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    // Leer la dirección de una captura, en el teléfono y sin internet
    implementation("com.google.mlkit:text-recognition:16.0.1")

    testImplementation("junit:junit:4.13.2")
    // org.json real para los tests JVM (el de android.jar es un stub)
    testImplementation("org.json:json:20240303")
}
