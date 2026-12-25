import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Fixed signing key so local builds and GitHub Actions builds share one signature.
// Settings live in keystore.properties at the project root (committed on purpose).
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}
val hasSigningKey = keystorePropsFile.exists() && keystoreProps.getProperty("storeFile") != null

android {
    namespace = "com.manh.panelsassistive"
    compileSdk = 35

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    defaultConfig {
        applicationId = "com.manh.panelsassistive"
        minSdk = 23
        targetSdk = 34
        versionCode = 40
        versionName = "0.4.0"
    }

    signingConfigs {
        if (hasSigningKey) {
            create("fixed") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storeType = keystoreProps.getProperty("storeType", "PKCS12")
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (hasSigningKey) signingConfig = signingConfigs.getByName("fixed")
        }
        getByName("release") {
            if (hasSigningKey) signingConfig = signingConfigs.getByName("fixed")
        }
    }
}

dependencies {
    // Required by LucideGlyphView for ResourcesCompat.getFont().
    implementation("androidx.core:core-ktx:1.15.0")
    // Lets the circle-search trigger call the hidden voice interaction service.
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
    // Optional shell bridge for freeform windows; inactive when Shizuku is missing.
    // 13.0.0 is the newest release whose manifest still allows minSdk 23.
    implementation("dev.rikka.shizuku:api:13.0.0")
    implementation("dev.rikka.shizuku:provider:13.0.0")
    // Reads the EXIF rotation of photos picked for the image widget (API 23+).
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    // Spring physics for the home screen's press/folder transitions (tiny).
    implementation("androidx.dynamicanimation:dynamicanimation:1.0.0")
}
