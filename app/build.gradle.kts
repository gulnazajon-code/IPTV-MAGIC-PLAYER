plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "app.iptv"
    compileSdk = 34
    defaultConfig { applicationId = "app.iptv"; minSdk = 21; targetSdk = 34; versionCode = 24; versionName = "2.4.3"; manifestPlaceholders["appLabel"] = "MifaTV" }
    // "dev" = the Apple TV redesign test build: its own app id and name, so it installs next to the normal MifaTV
    buildTypes {
        create("dev") {
            initWith(getByName("release")); applicationIdSuffix = ".dev"; versionNameSuffix = "-dev"
            manifestPlaceholders["appLabel"] = "MifaTV Dev"; matchingFallbacks += listOf("release")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    kotlinOptions { jvmTarget = "1.8" }

}
dependencies {
    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.3.1")
    implementation("androidx.media3:media3-ui:1.3.1")
    // Official VideoLAN LibVLC engine, added for side-by-side stream testing.
    implementation("org.videolan.android:libvlc-all:3.7.8")
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.core:core:1.13.1")
}
