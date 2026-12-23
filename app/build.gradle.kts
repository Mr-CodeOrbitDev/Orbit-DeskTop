plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.desktop11.cloud"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.desktop11.cloud"
        minSdk = 26
        targetSdk = 28 // required so the bundled Linux programs can run
        versionCode = 10 + (System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 0)
        versionName = "3.0.0"
        ndk { abiFilters += "arm64-v8a" }
    }
    val key = System.getenv("KEYSTORE_PASS")
    if (!key.isNullOrEmpty()) signingConfigs.create("own") {
        storeFile = rootProject.file("release.keystore")
        storePassword = key
        keyAlias = "orbit"
        keyPassword = key
    }
    buildTypes { release { signingConfig = signingConfigs.getByName(if (key.isNullOrEmpty()) "debug" else "own") } }
    packaging { jniLibs { useLegacyPackaging = true; keepDebugSymbols += "**/*.so" } }
    androidResources { noCompress += "bin" }
    lint { checkReleaseBuilds = false; abortOnError = false }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("org.apache.commons:commons-compress:1.26.2")
}
