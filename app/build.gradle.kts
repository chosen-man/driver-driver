plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val releaseKeystoreFile = providers.environmentVariable("DRIVER_DRIVER_KEYSTORE_FILE").orNull
val releaseKeystorePassword = providers.environmentVariable("DRIVER_DRIVER_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("DRIVER_DRIVER_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("DRIVER_DRIVER_KEY_PASSWORD").orNull
val hasReleaseSigning = listOf(
    releaseKeystoreFile,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { !it.isNullOrBlank() }

val preview = providers.gradleProperty("DRIVER_DRIVER_PREVIEW").orNull == "true"

android {
    namespace = "com.ubercharged.driverdriver"
    compileSdk = 37

    defaultConfig {
        applicationId = if (preview)
            "com.ubercharged.driverdriver.preview" else "com.ubercharged.driverdriver"
        manifestPlaceholders["appLabel"] = if (preview)
            "Driver Driver Preview" else "Driver Driver"
        minSdk = 26
        targetSdk = 37
        // Both apps include the optional Eden beta. Only the test app has isolated storage and updates.
        buildConfigField("boolean", "IS_PREVIEW_BUILD", preview.toString())
        versionCode = 20
        versionName = if (preview) "0.9.5-preview" else "0.9.5"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    val githubClientId = providers.gradleProperty("DRIVER_DRIVER_GITHUB_CLIENT_ID")
        .orElse("Ov23liumcKxrhXyRACDN")
        .get()
    val donationUrl = providers.gradleProperty("DRIVER_DRIVER_DONATION_URL")
        .orElse("https://www.paypal.com/donate?hosted_button_id=4FWKFJTKDMCJJ")
        .get()
    defaultConfig {
        buildConfigField("String", "GITHUB_CLIENT_ID", "\"$githubClientId\"")
        buildConfigField("String", "DONATION_URL", "\"$donationUrl\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystoreFile!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.browser:browser:1.10.0")
    implementation("com.google.zxing:core:3.5.4")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.work:work-runtime-ktx:2.11.0")
    implementation("androidx.documentfile:documentfile:1.1.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    // Compose brings an older Espresso that calls a removed InputManager method on Android 17.
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
