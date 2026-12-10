plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.rocha.jancarlauncher"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.rocha.jancarlauncher"
        minSdk = 27
        targetSdk = 36
        versionCode = 33
        versionName = "1.17.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // A central não valida assinatura (spec); assina com a chave de debug para o release ser instalável por adb.
            signingConfig = signingConfigs.getByName("debug")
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
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.osmdroid.android) // mapa com GPS (OpenStreetMap)
    implementation(libs.sceneview) // 3D dos veiculos (Filament/SceneView; modelos em assets/models)
    implementation(libs.androidx.media3.exoplayer) // funcoes embutidas do tablet: radio, musica e video
    implementation(libs.androidx.media3.ui) // PlayerView do video embutido

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
