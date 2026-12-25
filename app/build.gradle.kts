import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La llave de firma no vive en el repositorio: la compilacion la baja de los
// secretos y la deja en firma/ solo mientras dura. Si no esta, se compila con
// la llave de depuracion, que cambia en cada corrida y no sirve para actualizar.
val propiedadesFirma = rootProject.file("firma/llave.properties")
val archivoLlave = rootProject.file("firma/llave.jks")

android {
    namespace = "com.joseflores.aviso"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.joseflores.aviso"
        minSdk = 26
        targetSdk = 36
        versionCode = 11
        versionName = "0.1.10"
    }

    signingConfigs {
        if (propiedadesFirma.exists() && archivoLlave.exists()) {
            create("fija") {
                storeFile = archivoLlave
                storeType = "PKCS12"
                val datos = Properties()
                propiedadesFirma.inputStream().use { datos.load(it) }
                storePassword = datos.getProperty("storePassword")
                keyAlias = datos.getProperty("keyAlias")
                keyPassword = datos.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.findByName("fija")
        }
        release {
            // Esta primera version se prueba, no se publica. Sin minify.
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("fija")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.08.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // Pruebas que corren en el ordenador, sin telefono.
    testImplementation("junit:junit:4.13.2")
}
