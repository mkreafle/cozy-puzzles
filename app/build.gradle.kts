import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The signing key lives outside the project so it can't be uploaded by accident. Without it, everything but the
// signed release still builds.
val keyFolder = File(System.getenv("COZY_KEY_DIR") ?: "${System.getProperty("user.home")}/cozy-puzzles-key")
val key = keyFolder.resolve("key.properties").takeIf { it.exists() }?.let { file ->
    Properties().apply { file.inputStream().use { load(it) } }
}

android {
    namespace = "app.cozypuzzles"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        applicationId = "app.cozypuzzles"
        minSdk = 30 // Boox Palma runs Android 11
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.1"
    }
    signingConfigs {
        if (key != null) create("release") {
            storeFile = keyFolder.resolve(key.getProperty("storeFile"))
            storePassword = key.getProperty("password")
            keyAlias = key.getProperty("keyAlias")
            keyPassword = key.getProperty("password")
        }
    }
    buildTypes {
        debug {
            // Installs beside the real app, so testing can never touch its progress.
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            vcsInfo { include = false }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Deliberately no networking, analytics or advertising libraries.
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
