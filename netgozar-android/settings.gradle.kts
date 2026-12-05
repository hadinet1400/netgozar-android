pluginManagement {
    repositories {
        google()
        // آینهٔ رسمی Maven Central روی Google Cloud Storage. سرور اصلی
        // (repo.maven.apache.org) روی IP اشتراکی رانرهای گیت‌هاب گاهی
        // «429 Too Many Requests» می‌دهد و بیلد بی‌دلیل شکست می‌خورد؛
        // این آینه همان محتوا را بدون محدودیت نرخ می‌دهد.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "NetGozar"
include(":app")
