plugins { alias(libs.plugins.android.application) }
android {
    namespace = "com.tacticalcompass.tools"
    compileSdk = 36
    sourceSets.getByName("main").kotlin.srcDir("../shared/src/main/java")
    defaultConfig {
        minSdk = 30
        targetSdk = 36
        versionCode = 4
        versionName = "2.2.0"
    }
}
