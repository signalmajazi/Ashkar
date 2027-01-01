plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// شمارهٔ بیلد از GitHub Actions می‌آید تا نسخهٔ هر بیلد با قبلی یکی نباشد
val ashkarBuildNumber = (project.findProperty("ashkarBuildNumber") as String?)?.toIntOrNull() ?: 0
val ashkarVersionCode = 2000 + ashkarBuildNumber
val ashkarVersionName = "2.0.$ashkarBuildNumber"

android {
    namespace = "ir.ashkar.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "ir.ashkar.app"
        minSdk = 26
        targetSdk = 35
        versionCode = ashkarVersionCode
        versionName = ashkarVersionName
        resourceConfigurations += listOf("fa", "en")
    }

    signingConfigs {
        create("release") {
            // کلید امضای ثابت پروژه؛ همهٔ نسخه‌ها با همین کلید روی هم نصب می‌شوند
            storeFile = rootProject.file("keystore/ashkar-release.p12")
            storeType = "PKCS12"
            storePassword = "ashkar2026"
            keyAlias = "ashkar"
            keyPassword = "ashkar2026"
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        buildConfig = true
        aidl = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // یک APK یونیورسال برای همهٔ معماری‌ها؛ هیچ split جداگانه‌ای ساخته نمی‌شود
    splits {
        abi { isEnable = false }
        density { isEnable = false }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.3")

    // Shizuku: دریافت مجوز ADB برای بستن کامل برنامه‌ها بدون روت
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
