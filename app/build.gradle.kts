plugins {
    // AGP 9 compiles Kotlin itself - no separate kotlin-android plugin.
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.tacticalcompass.watchface"
    compileSdk = 36
    sourceSets.getByName("main").kotlin.srcDir("../shared/src/main/java")

    defaultConfig {
        applicationId = "com.tacticalcompass.watchface"
        // Wear OS 3.5 (API 30) covers a Galaxy Watch 5 that never took the Wear OS 4 update;
        // everything up to Watch Ultra / One UI 8 Watch is forward compatible.
        minSdk = 30
        targetSdk = 36
        versionCode = 4
        versionName = "2.2.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.health.services.client)

    implementation(libs.watchface)
    implementation(libs.watchface.style)
    implementation(libs.watchface.complications.rendering)
    implementation(libs.watchface.complications.data.source.ktx)
    implementation(libs.watchface.editor)

    testImplementation(libs.junit)
}
