plugins { alias(libs.plugins.android.application) }
android {
    namespace = "com.tacticalcompass.qface"
    compileSdk = 36
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = false
        }
    }
    defaultConfig {
        minSdk = 34
        targetSdk = 36
        versionCode = 4
        versionName = "2.2.0"
    }
}

// WFF packages must contain resources only, including on AGP with built-in Kotlin.
configurations.matching { it.name.endsWith("RuntimeClasspath") }.configureEach {
    exclude(group = "org.jetbrains.kotlin")
}
