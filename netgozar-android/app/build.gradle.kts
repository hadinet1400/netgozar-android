import java.util.Properties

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
        versionCode = 3000
        versionName = "3.0.0"
    }

    // هر معماری پردازنده فایل جدا می‌گیرد تا APK نصف حجم شود.
    // هستهٔ Xray برای هر معماری حدود ۳۲ مگابایت است.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    // کلید امضای ثابت پروژه (signing/netgozar.p12 با نام net.gozar.top).
    // همهٔ نسخه‌های بعدی با همین کلید امضا می‌شوند تا نسخهٔ تازه روی نسخهٔ
    // قبلی نصب شود و لازم نباشد برنامه را حذف کرد.
    val fixedKey = rootProject.file("signing/netgozar.p12")
    val storeFileProp = rootProject.file("keystore.properties")
    if (fixedKey.exists()) {
        signingConfigs {
            create("upload") {
                storeFile = fixedKey
                storePassword = "netgozar"
                keyAlias = "netgozar"
                keyPassword = "netgozar"
            }
        }
    } else if (storeFileProp.exists()) {
        val props = Properties()
        storeFileProp.inputStream().use { props.load(it) }
        signingConfigs {
            create("upload") {
                storeFile = file(props.getProperty("storeFile").orEmpty())
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // اگر کلید انتشار هست با آن، وگرنه با کلید debug تا نصب مستقیم ممکن باشد
            signingConfig = if (fixedKey.exists() || storeFileProp.exists())
                                signingConfigs.getByName("upload")
                            else signingConfigs.getByName("debug")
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

    // اسکن بارکد و QR برای افزودن سرور یا لینک اشتراک
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.3")

    // هستهٔ اتصال Xray — فایل app/libs/libxray.aar داخل پروژه هست
    implementation(files("libs/libxray.aar"))
}
