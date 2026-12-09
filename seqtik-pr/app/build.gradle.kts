plugins { id("com.android.application") }
android {
    namespace = "com.josxtm.seqtikpr"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.josxtm.seqtikpr"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0-alpha"
    }
    buildTypes { getByName("release") { signingConfig = signingConfigs.getByName("debug") } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies { testImplementation("junit:junit:4.13.2") }
