plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.wriggleblast.game"
    compileSdk = 35
    defaultConfig { applicationId = "com.wriggleblast.game.v2preview"; minSdk = 24; targetSdk = 35; versionCode = 34; versionName = "0.24.0-playtest" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
