plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
dependencies { implementation("androidx.activity:activity-ktx:1.9.3") }
android {
    namespace = "it.jinginx.stickermanager"
    compileSdk = 35
    defaultConfig {
        applicationId = "it.jinginx.stickermanager"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "CONTENT_PROVIDER_AUTHORITY", "\"it.jinginx.stickermanager.stickercontentprovider\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
