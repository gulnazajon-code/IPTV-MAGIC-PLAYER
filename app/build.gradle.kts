plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "app.iptv"
    compileSdk = 36
    defaultConfig { applicationId = "app.iptv"; minSdk = 23; targetSdk = 35; versionCode = 26; versionName = "2.6.0"; manifestPlaceholders["appLabel"] = "IPTV MAGIC PLAYER" }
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
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.core:core:1.13.1")
    implementation("com.caverock:androidsvg-aar:1.4")
}
