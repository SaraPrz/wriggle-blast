plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.wriggleblast.game"
    compileSdk = 35
    defaultConfig { applicationId = "com.wriggleblast.game.v2preview"; minSdk = 24; targetSdk = 35; versionCode = 27; versionName = "0.19.0-tech-preview.1" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
