plugins {
    id("com.android.application")
}

android {
    namespace = "ch.gerhardt.yacw"
    compileSdk = 37

    defaultConfig {
        applicationId = "ch.gerhardt.yacw"
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "1.1.2"
    }

    // Release signing only where the credentials exist (~/.gradle/gradle.properties: YACW_STORE_FILE,
    // YACW_STORE_PASSWORD, YACW_KEY_ALIAS, YACW_KEY_PASSWORD). Without them the release APK stays unsigned,
    // e.g. on the F-Droid build server, which signs with its own key.
    val storeFilePath = providers.gradleProperty("YACW_STORE_FILE").orNull
    signingConfigs {
        if (storeFilePath != null) {
            create("release") {
                storeFile = file(storeFilePath)
                storePassword = providers.gradleProperty("YACW_STORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("YACW_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("YACW_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            if (storeFilePath != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
    }
    // Per-app language in the Android settings (Android 13+): every values-XX folder becomes a selectable language.
    androidResources {
        generateLocaleConfig = true
        // only the languages the app is translated into (the libraries bring many more)
        localeFilters += listOf("en", "de", "fr", "it", "es", "pt", "nl", "pl", "sv", "da", "cs")
    }
    // No Google Play Services, Firebase, ads, analytics or billing libraries are used.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.preference:preference:1.2.1")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
}
