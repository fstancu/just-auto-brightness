plugins {
    id("com.android.application")
}

android {
    namespace = "com.fstancu.justautobrightness"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.fstancu.justautobrightness"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    val releaseKeystoreFile = System.getenv("KEYSTORE_FILE")
    val releaseKeystorePassword = System.getenv("KEYSTORE_PASSWORD")
    val releaseKeyAlias = System.getenv("KEY_ALIAS")
    val releaseKeyPassword = System.getenv("KEY_PASSWORD")
    val hasAnyReleaseSigningValue = listOf(
        releaseKeystoreFile,
        releaseKeystorePassword,
        releaseKeyAlias,
        releaseKeyPassword
    ).any { !it.isNullOrBlank() }
    val releaseKeystoreExists = releaseKeystoreFile?.let { file(it).isFile } == true
    val hasReleaseSigning = !releaseKeystoreFile.isNullOrBlank() &&
        !releaseKeystorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank() &&
        releaseKeystoreExists
    if (hasAnyReleaseSigningValue && !hasReleaseSigning) {
        error("Release signing requires a valid KEYSTORE_FILE and all three release credentials.")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystoreFile!!)
                storePassword = releaseKeystorePassword!!
                keyAlias = releaseKeyAlias!!
                keyPassword = releaseKeyPassword!!
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    // Run Gradle on JDK 27 while keeping Android bytecode on the Java 17 target.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set("just-auto-brightness-v${variant.versionName.get()}.apk")
        }
    }
}