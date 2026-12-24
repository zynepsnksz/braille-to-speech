plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.chaquopy) // Python modülünü telefonda çalıştırır
}

android {
    namespace = "com.brailleokuyucu.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.brailleokuyucu.app"
        minSdk = 28 // ImageDecoder, fotoğrafın EXIF yönünü kendisi uygular
        targetSdk = 35
        versionCode = 4
        versionName = "0.3.1"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") // x86_64: emülatör
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

chaquopy {
    defaultConfig {
        // OpenCV'nin Android paketi yalnızca Python 3.10'a kadar var. Derleyen bilgisayarda da
        // Python 3.10 kurulu olmalı.
        version = "3.10"
        pip {
            install("numpy==1.23.3")
            install("opencv-python==4.5.1.48")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)

    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)

    testImplementation(libs.junit)
    testImplementation(libs.json) // android.jar içindeki org.json birim testlerde boştur
    testImplementation(libs.mockwebserver)
}
