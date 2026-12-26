import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val baseUrl = providers.gradleProperty("yatzo.baseUrl").getOrElse("https://yatzo.federicoraponi.it")
val appVersion = providers.gradleProperty("yatzo.versionName").get()
val releaseKeystore: String? = providers.environmentVariable("YATZO_KEYSTORE_FILE").orNull

android {
    namespace = "it.federicoraponi.yatzo"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = providers.gradleProperty("yatzo.applicationId").getOrElse("it.federicoraponi.yatzo")
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = appVersion.split(".").fold(0) { code, part -> code * 100 + part.toInt() } // 1.2.3 is 10203
        versionName = appVersion
        buildConfigField("String", "BASE_URL", "\"$baseUrl\"")
        // Where to look for newer releases.
        val repository = providers.gradleProperty("yatzo.repository").getOrElse("Federiko98-Development/yatzo")
        buildConfigField("String", "REPOSITORY", "\"$repository\"")
        // Invite links and passkeys belong to the site the app is built for.
        manifestPlaceholders["host"] = URI(baseUrl).host
        resValue("string", "asset_statements", """[{\"include\": \"$baseUrl/.well-known/assetlinks.json\"}]""")
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = providers.environmentVariable("YATZO_KEYSTORE_PASSWORD").get()
                keyAlias = "yatzo"
                keyPassword = providers.environmentVariable("YATZO_KEYSTORE_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        buildConfig = true
        resValues = true
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.activity.compose)
}
