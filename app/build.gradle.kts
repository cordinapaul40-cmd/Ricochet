plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val numero = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
val cle: String? = System.getenv("RICOCHET_CLE")

android {
    namespace = "app.ricochet"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.ricochet"
        minSdk = 33
        targetSdk = 35
        versionCode = numero
        versionName = "0.1.$numero"
    }
    if (cle != null) signingConfigs.create("perso") {
        storeFile = file(cle); storePassword = System.getenv("RICOCHET_MOT_DE_PASSE")
        keyAlias = "ricochet"; keyPassword = System.getenv("RICOCHET_MOT_DE_PASSE")
    }
    buildTypes {
        release {
            isMinifyEnabled = true; isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = if (cle != null) signingConfigs.getByName("perso") else signingConfigs.getByName("debug")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
