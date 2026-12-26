plugins { id("com.android.application") version "8.9.3" }
android {
    namespace = "com.axiomos.cam"
    compileSdk = 35
    ndkVersion = "28.2.13676358"
    defaultConfig {
        applicationId = "com.axiomos.cam"
        minSdk = 31
        targetSdk = 35
        versionCode = 100
        versionName = "1.0.0"
        ndk { abiFilters += listOf("arm64-v8a","armeabi-v7a","x86_64") }
        externalNativeBuild { cmake { arguments += listOf("-DANDROID_STL=c++_static","-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON") } }
    }
    externalNativeBuild { cmake { path=file("src/main/cpp/CMakeLists.txt"); version="3.22.1" } }
    compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
    buildTypes { getByName("release") { isMinifyEnabled=false; isDebuggable=false } }
}
