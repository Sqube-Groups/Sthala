plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin)
    alias(libs.plugins.compose)
    alias(libs.plugins.serialization)
}

// Signing files stay outside the project: sthala.p12 and password. See play-store/SIGNING_GUIDE.md.
val keys = File(System.getenv("STHALA_KEYS") ?: "${System.getProperty("user.home")}/.android/sthala-signing")
val secret = providers.fileContents(layout.projectDirectory.file(File(keys, "password").path)).asText.map { it.trim() }

android {
    namespace = "com.sqube.sthala"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.sqube.sthala"
        minSdk = 29 // older versions can only save to the gallery with a permission for all files
        targetSdk = 36
        versionCode = 3
        versionName = "1.2"
    }

    signingConfigs {
        create("release") {
            if (secret.isPresent) {
                storeFile = File(keys, "sthala.p12")
                storePassword = secret.get()
                keyAlias = "sthala"
                keyPassword = secret.get()
            }
        }
    }

    buildTypes {
        debug { applicationIdSuffix = ".dev" } // sits next to the real app
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = if (secret.isPresent) signingConfigs.getByName("release") else null
        }
    }

    androidResources { noCompress += "ttf" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions.unitTests.isReturnDefaultValues = true
    dependenciesInfo.includeInApk = false

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.exif)
    implementation(libs.serialization.json)
    implementation(libs.coroutines)
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
}
