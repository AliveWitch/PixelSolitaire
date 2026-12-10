import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Данные release-подписи хранятся вне Git: keystore.properties в корне проекта.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        FileInputStream(keystorePropertiesFile).use { load(it) }
    }
}

// Боевые ID блоков рекламы передаются при сборке:
// .\gradlew assembleRelease -PyandexInterstitialAdUnitId=ваш-id -PyandexRewardedAdUnitId=ваш-id
// Без них release собирается без рекламы, чтобы в магазин не попал демоблок.
val yandexInterstitialAdUnitId =
    (findProperty("yandexInterstitialAdUnitId") as String?)?.trim().orEmpty()
val yandexRewardedAdUnitId =
    (findProperty("yandexRewardedAdUnitId") as String?)?.trim().orEmpty()

android {
    namespace = "com.example.pixelsolitaire"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "ru.alivewitch.pixelsolitaire"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // добавим viewBinding
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // В debug всегда используются демонстрационные блоки Яндекса.
            buildConfigField(
                "String",
                "YANDEX_INTERSTITIAL_AD_UNIT_ID",
                "\"demo-interstitial-yandex\""
            )
            buildConfigField(
                "String",
                "YANDEX_REWARDED_AD_UNIT_ID",
                "\"demo-rewarded-yandex\""
            )
        }
        release {
            // Без keystore.properties release собирается неподписанным.
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            // Пустой ID отключает рекламу в release до получения боевого блока.
            buildConfigField(
                "String",
                "YANDEX_INTERSTITIAL_AD_UNIT_ID",
                "\"$yandexInterstitialAdUnitId\""
            )
            buildConfigField(
                "String",
                "YANDEX_REWARDED_AD_UNIT_ID",
                "\"$yandexRewardedAdUnitId\""
            )
            optimization {
                enable = true
                keepRules {
                    files.add(file("proguard-rules.pro"))
                }
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.material)
    implementation(libs.yandex.mobileads)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
