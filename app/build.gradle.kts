import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Assinatura fixa do Mya Car (2026-12-17): a chave privada NUNCA entra no repositório.
// Build local: propriedades em ~/workspace/mya-car-signing/signing.properties (fora do repo) +
// mya-car.keystore ao lado. GitHub Actions: segredos MYA_CAR_KEYSTORE_BASE64 / MYA_CAR_STORE_PASSWORD /
// MYA_CAR_KEY_PASSWORD / MYA_CAR_KEY_ALIAS (o workflow grava os arquivos fora do checkout).
// Sem a chave, o release cai para a assinatura de debug (só para teste — NÃO distribuir assim,
// porque cada máquina gera uma chave de debug diferente e o Android recusa instalar por cima).
val signingPropsFile = file(
    providers.gradleProperty("myaCarSigningProps").orNull
        ?: System.getenv("MYA_CAR_SIGNING_PROPS")
        ?: "${System.getProperty("user.home")}/workspace/mya-car-signing/signing.properties"
)
val signingProps = Properties().apply {
    if (signingPropsFile.exists()) signingPropsFile.inputStream().use { load(it) }
}
val fixedKeystore = signingProps.getProperty("keystoreFile")?.let { file(it) }
    ?: signingPropsFile.parentFile?.resolve("mya-car.keystore")
val hasFixedSigning = signingProps.getProperty("storePassword") != null && fixedKeystore?.exists() == true

android {
    namespace = "com.rocha.jancarlauncher"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        // Pacote próprio do Mya Car (2026-12-17): instala sem desinstalar o antigo
        // (com.rocha.jancarlauncher) e, com a assinatura fixa, as próximas versões instalam por cima.
        // Configurações/fotos do app antigo não migram (são outro aplicativo para o Android).
        applicationId = "com.mya.car"
        minSdk = 27
        targetSdk = 36
        versionCode = 35
        versionName = "1.18.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Client ID do app de desenvolvedor do Spotify (não é segredo). Vazio = a usuária cola o dela
        // na tela do Spotify dentro do app. Para embutir: -PspotifyClientId=... ou env SPOTIFY_CLIENT_ID.
        val spotifyClientId = providers.gradleProperty("spotifyClientId").orNull
            ?: System.getenv("SPOTIFY_CLIENT_ID") ?: ""
        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"$spotifyClientId\"")
    }

    signingConfigs {
        if (hasFixedSigning) {
            create("myaCar") {
                storeFile = fixedKeystore
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias") ?: "mya-car"
                keyPassword = signingProps.getProperty("keyPassword") ?: signingProps.getProperty("storePassword")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Assinatura fixa quando a chave está disponível (build oficial); debug só como reserva de teste.
            signingConfig = if (hasFixedSigning) signingConfigs.getByName("myaCar")
                else signingConfigs.getByName("debug")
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
