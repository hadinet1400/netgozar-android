plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "top.netgozar.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "top.netgozar.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1700
        versionName = "1.7.0"

        // هستهٔ Xray (libXray.aar) همراه پروژه است.
        // گوشی‌های واقعی: arm64-v8a و armeabi-v7a. برای تست روی شبیه‌ساز x86_64 را هم اضافه کنید.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "META-INF/DEPENDENCIES",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*"
        )
    }

    // اگر فایل بومی هسته (libxray.aar) در app/libs نبود، بیلد با پیام روشن متوقف می‌شود
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")

    // نسخه‌ها مستقیم نوشته شده‌اند تا به نسخه‌گذاری BOM وابسته نباشیم
    val compose = "1.7.0"
    implementation("androidx.compose.ui:ui:$compose")
    implementation("androidx.compose.ui:ui-graphics:$compose")
    implementation("androidx.compose.ui:ui-tooling-preview:$compose")
    implementation("androidx.compose.material3:material3:1.3.0")
    implementation("androidx.compose.material:material-icons-extended:$compose")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    debugImplementation("androidx.compose.ui:ui-tooling:$compose")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // هستهٔ اتصال Xray — فایل app/libs/libxray.aar داخل پروژه هست
    implementation(files("libs/libxray.aar"))
}
